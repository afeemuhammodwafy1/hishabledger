package com.wafyro.hishabledger

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class DataSafetyAndBackupTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun newStore(): LocalStore = LocalStore(tempFolder.root, null)

    private fun sampleShop(id: String = "s1", name: String = "Rahman Store", deletedAt: Long = 0L) =
        Shop(id = id, name = name, phone = "01700000000", address = "Dhaka", createdAt = 1000L, type = PartyType.SHOP, deletedAt = deletedAt)

    private fun sampleTx(
        id: String = "t1",
        shopId: String = "s1",
        amount: Long = 500L,
        type: TxType = TxType.DUE,
        ts: Long = 2000L,
        deletedAt: Long = 0L
    ) = Tx(id = id, shopId = shopId, amount = amount, type = type, note = "test", timestamp = ts, deletedAt = deletedAt, transactionDate = ts)

    @Test
    fun missingDatabaseReturnsEmptyOnFirstLaunch() {
        val store = newStore()
        assertTrue(store.readState() is StorageReadResult.Empty)
        assertFalse(store.isWriteBlocked)
    }

    @Test
    fun saveAndReadRoundTripAndCreatesLastKnownGoodSnapshot() {
        val store = newStore()
        val s1 = sampleShop()
        val t1 = sampleTx(amount = 1200L)
        store.save(listOf(s1), listOf(t1))

        // Second save should rotate the first valid file into hishab_data.bak.json
        val t2 = sampleTx(id = "t2", amount = 300L, type = TxType.PAYMENT)
        store.save(listOf(s1), listOf(t1, t2))

        val loaded = store.readState() as StorageReadResult.Success
        assertEquals(1, loaded.shops.size)
        assertEquals(2, loaded.txs.size)

        val bak = store.readLastKnownGood()
        assertNotNull(bak)
        assertEquals(1, bak!!.txs.size)
    }

    @Test
    fun corruptedJsonLocksWritesAndPreservesOriginalFile() {
        val store = newStore()
        val live = tempFolder.root.resolve(LocalStore.DATA_FILE_NAME)
        val corruptText = "{broken json!!!"
        live.writeText(corruptText, Charsets.UTF_8)

        val state = store.readState()
        assertTrue(state is StorageReadResult.Corrupted)
        assertTrue(store.isWriteBlocked)
        assertEquals(corruptText, live.readText(Charsets.UTF_8))

        val preservedCopy = (state as StorageReadResult.Corrupted).preservedCopyPath
        assertNotNull(preservedCopy)
        assertEquals(corruptText, java.io.File(preservedCopy!!).readText(Charsets.UTF_8))

        // Normal save must throw and leave the original file untouched.
        assertThrows(IOException::class.java) {
            store.save(emptyList(), emptyList())
        }
        assertEquals(corruptText, live.readText(Charsets.UTF_8))
    }

    @Test
    fun emptyAndTruncatedFilesAreNeverTreatedAsEmptyLedger() {
        val live = tempFolder.root.resolve(LocalStore.DATA_FILE_NAME)
        live.writeText("", Charsets.UTF_8)
        assertTrue(newStore().readState() is StorageReadResult.Corrupted)

        live.writeText("""{"format":"hishab-ledger-backup","version":2,"shops":[""", Charsets.UTF_8)
        assertTrue(newStore().readState() is StorageReadResult.Corrupted)
    }

    @Test
    fun unsupportedFutureSchemaVersionIsDetectedAndWriteLocked() {
        val live = tempFolder.root.resolve(LocalStore.DATA_FILE_NAME)
        live.writeText(
            """{"format":"hishab-ledger-backup","version":99,"shops":[],"transactions":[]}""",
            Charsets.UTF_8
        )
        val store = newStore()
        val state = store.readState()
        assertTrue(state is StorageReadResult.UnsupportedVersion)
        assertEquals(99, (state as StorageReadResult.UnsupportedVersion).version)
        assertTrue(store.isWriteBlocked)
    }

    @Test
    fun recoveryOverwriteRestoresFromValidBackup() {
        val store = newStore()
        val live = tempFolder.root.resolve(LocalStore.DATA_FILE_NAME)
        live.writeText("NOT_JSON", Charsets.UTF_8)
        assertTrue(store.readState() is StorageReadResult.Corrupted)

        // Explicit recovery write succeeds and unlocks storage
        store.save(listOf(sampleShop()), listOf(sampleTx()), allowRecoveryOverwrite = true)
        assertFalse(store.isWriteBlocked)
        val loaded = store.readState() as StorageReadResult.Success
        assertEquals(1, loaded.shops.size)
        assertEquals(1, loaded.txs.size)
    }

    @Test
    fun backupValidationAcceptsLegacyBakiFormatAndV1WithoutVersion() {
        val legacyJson = """
            {
              "format": "baki-backup",
              "shops": [{"id": "a1", "name": "Legacy Shop"}],
              "transactions": [{"id": "x1", "shopId": "a1", "amount": 250, "type": "DUE"}]
            }
        """.trimIndent()
        val res = LocalStore.validateBackupJson(legacyJson)
        assertTrue(res is BackupValidationResult.Valid)
        val valid = res as BackupValidationResult.Valid
        assertEquals(1, valid.shops.size)
        assertEquals(250L, valid.txs.first().amount)
        assertEquals(1, valid.schemaVersion)
    }

    @Test
    fun backupValidationRejectsDuplicatesInvalidIdsTypesAmountsAndRefs() {
        val dupShop = """{"format":"hishab-ledger-backup","version":2,"shops":[{"id":"s1","name":"A"},{"id":"s1","name":"B"}],"transactions":[]}"""
        assertTrue(LocalStore.validateBackupJson(dupShop) is BackupValidationResult.Invalid)

        val dupTx = """{"format":"hishab-ledger-backup","version":2,"shops":[{"id":"s1","name":"A"}],"transactions":[{"id":"t1","shopId":"s1","amount":10,"type":"DUE"},{"id":"t1","shopId":"s1","amount":20,"type":"DUE"}]}"""
        assertTrue(LocalStore.validateBackupJson(dupTx) is BackupValidationResult.Invalid)

        val blankShopName = """{"format":"hishab-ledger-backup","version":2,"shops":[{"id":"s1","name":"   "}],"transactions":[]}"""
        assertTrue(LocalStore.validateBackupJson(blankShopName) is BackupValidationResult.Invalid)

        val blankShopId = """{"format":"hishab-ledger-backup","version":2,"shops":[{"id":"","name":"A"}],"transactions":[]}"""
        assertTrue(LocalStore.validateBackupJson(blankShopId) is BackupValidationResult.Invalid)

        val floatAmount = """{"format":"hishab-ledger-backup","version":2,"shops":[{"id":"s1","name":"A"}],"transactions":[{"id":"t1","shopId":"s1","amount":10.5,"type":"DUE"}]}"""
        assertTrue(LocalStore.validateBackupJson(floatAmount) is BackupValidationResult.Invalid)

        val zeroAmount = """{"format":"hishab-ledger-backup","version":2,"shops":[{"id":"s1","name":"A"}],"transactions":[{"id":"t1","shopId":"s1","amount":0,"type":"DUE"}]}"""
        assertTrue(LocalStore.validateBackupJson(zeroAmount) is BackupValidationResult.Invalid)

        val negAmount = """{"format":"hishab-ledger-backup","version":2,"shops":[{"id":"s1","name":"A"}],"transactions":[{"id":"t1","shopId":"s1","amount":-50,"type":"DUE"}]}"""
        assertTrue(LocalStore.validateBackupJson(negAmount) is BackupValidationResult.Invalid)

        val badType = """{"format":"hishab-ledger-backup","version":2,"shops":[{"id":"s1","name":"A"}],"transactions":[{"id":"t1","shopId":"s1","amount":50,"type":"MAGIC"}]}"""
        assertTrue(LocalStore.validateBackupJson(badType) is BackupValidationResult.Invalid)

        val missingShopRef = """{"format":"hishab-ledger-backup","version":2,"shops":[{"id":"s1","name":"A"}],"transactions":[{"id":"t1","shopId":"ghost","amount":50,"type":"DUE"}]}"""
        assertTrue(LocalStore.validateBackupJson(missingShopRef) is BackupValidationResult.Invalid)

        val negativeTs = """{"format":"hishab-ledger-backup","version":2,"shops":[{"id":"s1","name":"A","createdAt":-5}],"transactions":[]}"""
        assertTrue(LocalStore.validateBackupJson(negativeTs) is BackupValidationResult.Invalid)

        val wrongFormat = """{"format":"other-app","version":2,"shops":[],"transactions":[]}"""
        assertTrue(LocalStore.validateBackupJson(wrongFormat) is BackupValidationResult.Invalid)

        val nonObjectTx = """{"format":"hishab-ledger-backup","version":2,"shops":[{"id":"s1","name":"A"}],"transactions":["bad"]}"""
        assertTrue(LocalStore.validateBackupJson(nonObjectTx) is BackupValidationResult.Invalid)
    }

    @Test
    fun backupValidationRejectsOverflowingDataset() {
        val huge = Long.MAX_VALUE
        val json = """
            {
              "format": "hishab-ledger-backup",
              "version": 2,
              "shops": [{"id": "s1", "name": "Big"}],
              "transactions": [
                {"id": "t1", "shopId": "s1", "amount": $huge, "type": "DUE"},
                {"id": "t2", "shopId": "s1", "amount": 100, "type": "DUE"}
              ]
            }
        """.trimIndent()
        val res = LocalStore.validateBackupJson(json)
        assertTrue(res is BackupValidationResult.Invalid)
    }

    @Test
    fun applyRestoreMergeIsDeterministicAndDeduplicates() {
        val s1 = sampleShop("s1", "One")
        val s2 = sampleShop("s2", "Two")
        val t1 = sampleTx("t1", "s1", 100L)
        val t2 = sampleTx("t2", "s2", 200L)

        val merged = LocalStore.applyRestore(
            existingShops = listOf(s1),
            existingTxs = listOf(t1),
            incomingShops = listOf(s1, s2),
            incomingTxs = listOf(t1, t2),
            replace = false
        )
        assertEquals(2, merged.shops.size)
        assertEquals(2, merged.txs.size)
        assertEquals(1, merged.addedShops)
        assertEquals(1, merged.skippedDuplicateShops)
        assertEquals(1, merged.addedTxs)
        assertEquals(1, merged.skippedDuplicateTxs)
    }

    @Test
    fun applyRestoreReplaceReplacesEntireLedger() {
        val s1 = sampleShop("s1", "Old")
        val s2 = sampleShop("s2", "New")
        val replaced = LocalStore.applyRestore(
            existingShops = listOf(s1),
            existingTxs = listOf(sampleTx("t1", "s1", 500L)),
            incomingShops = listOf(s2),
            incomingTxs = listOf(sampleTx("t2", "s2", 900L)),
            replace = true
        )
        assertEquals(listOf(s2), replaced.shops)
        assertEquals(1, replaced.txs.size)
        assertEquals("t2", replaced.txs.first().id)
    }

    @Test
    fun legacyMigrationSucceedsAndIsIdempotent() {
        val oldFile = tempFolder.root.resolve("baki_data.json")
        val newFile = tempFolder.root.resolve(LocalStore.DATA_FILE_NAME)
        val tmpFile = tempFolder.root.resolve("migrate.tmp")
        val validJson = newStore().encode(listOf(sampleShop()), listOf(sampleTx()))
        oldFile.writeText(validJson, Charsets.UTF_8)

        assertEquals(MigrationOutcome.Migrated, migrateLegacyFiles(oldFile, newFile, tmpFile))
        assertTrue(newFile.exists())
        assertFalse(oldFile.exists())
        assertTrue(LocalStore.validateBackupJson(newFile.readText(Charsets.UTF_8)) is BackupValidationResult.Valid)

        // Running again must not corrupt or overwrite.
        assertEquals(MigrationOutcome.AlreadyMigrated, migrateLegacyFiles(oldFile, newFile, tmpFile))
    }

    @Test
    fun legacyMigrationFallsBackWhenRenameFailsAndPreservesInvalidSource() {
        val oldFile = tempFolder.root.resolve("baki_data.json")
        val newFile = tempFolder.root.resolve(LocalStore.DATA_FILE_NAME)
        val tmpFile = tempFolder.root.resolve("migrate.tmp")
        val validJson = newStore().encode(listOf(sampleShop()), listOf(sampleTx()))
        oldFile.writeText(validJson, Charsets.UTF_8)

        assertEquals(MigrationOutcome.Migrated, migrateLegacyFiles(oldFile, newFile, tmpFile, allowRename = false))
        assertTrue(newFile.exists())

        // Invalid legacy file must be preserved untouched and never written to destination.
        val badOld = tempFolder.root.resolve("bad_baki.json")
        val badNew = tempFolder.root.resolve("bad_dest.json")
        badOld.writeText("{corrupt", Charsets.UTF_8)
        val outcome = migrateLegacyFiles(badOld, badNew, tempFolder.root.resolve("bad.tmp"))
        assertTrue(outcome is MigrationOutcome.Failed)
        assertTrue(badOld.exists())
        assertFalse(badNew.exists())
    }

    @Test
    fun versionRemainsStrictly200And4() {
        assertEquals("2.0.0", APP_VERSION)
        assertEquals(4, APP_VERSION_CODE)
    }

    @Test
    fun transactionEditingIsDisabledWhileDeleteRestoreAndShopEditRemain() {
        val methods = HishabViewModel::class.java.declaredMethods.map { it.name }.toSet()
        assertFalse("updateTx must not exist", "updateTx" in methods)
        assertTrue("addTx must remain", "addTx" in methods)
        assertTrue("softDeleteTx must remain", "softDeleteTx" in methods)
        assertTrue("restoreTx must remain", "restoreTx" in methods)
        assertTrue("purgeTxForever must remain", "purgeTxForever" in methods)
        assertTrue("updateShop must remain", "updateShop" in methods)
    }
}
