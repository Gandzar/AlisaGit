package dev.bagja.alisagit.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadStorageHelperTest {

    @Test
    fun classifyStorageDetectsLocalSdOtgAndExternalProvider() {
        assertEquals(
            StorageKind.LOCAL,
            DownloadStorageHelper.classifyStorage("com.android.externalstorage.documents", "primary:Download/AlisaGit")
        )
        assertEquals(
            StorageKind.LOCAL,
            DownloadStorageHelper.classifyStorage("com.android.externalstorage.documents", "home:Builds")
        )
        assertEquals(
            StorageKind.SD_CARD,
            DownloadStorageHelper.classifyStorage("com.android.externalstorage.documents", "1A2B-3C4D:AlisaGit")
        )
        assertEquals(
            StorageKind.USB_OTG,
            DownloadStorageHelper.classifyStorage("com.android.externalstorage.documents", "99AA-BBCC:USB_OTG")
        )
        assertEquals(
            StorageKind.USB_OTG,
            DownloadStorageHelper.classifyStorage("com.android.externalstorage.documents", "5566-7788:Data", "My OTG Drive")
        )
        assertEquals(
            StorageKind.EXTERNAL_PROVIDER,
            DownloadStorageHelper.classifyStorage("com.google.android.apps.docs.storage", "acc=1:doc=42")
        )
    }

    @Test
    fun buildFriendlyLabelFormatsCleanly() {
        assertEquals("Lokal • AlisaGit", DownloadStorageHelper.buildFriendlyLocationLabel(StorageKind.LOCAL, "AlisaGit"))
        assertEquals("SD Card • Builds", DownloadStorageHelper.buildFriendlyLocationLabel(StorageKind.SD_CARD, "Builds"))
        assertEquals("USB OTG • Backup", DownloadStorageHelper.buildFriendlyLocationLabel(StorageKind.USB_OTG, "Backup"))
        assertEquals("Eksternal • Drive", DownloadStorageHelper.buildFriendlyLocationLabel(StorageKind.EXTERNAL_PROVIDER, "Drive"))
    }

    @Test
    fun resolveUniqueFileNameHandlesDuplicatesAndExtensions() {
        assertEquals("app.apk", DownloadStorageHelper.resolveUniqueFileName("app.apk", emptySet()))
        assertEquals("app (1).apk", DownloadStorageHelper.resolveUniqueFileName("app.apk", setOf("app.apk")))
        assertEquals(
            "app (2).apk",
            DownloadStorageHelper.resolveUniqueFileName("app.apk", setOf("APP.APK", "app (1).apk"))
        )
        assertEquals("README (1)", DownloadStorageHelper.resolveUniqueFileName("README", setOf("readme")))
    }

    @Test
    fun storageModeFromIdFallsBackSafely() {
        assertEquals(DownloadStorageMode.SAVED_FOLDER, DownloadStorageMode.fromId("SAVED_FOLDER"))
        assertEquals(DownloadStorageMode.ASK_EVERY_TIME, DownloadStorageMode.fromId("ASK_EVERY_TIME"))
        assertEquals(DownloadStorageMode.SAVED_FOLDER, DownloadStorageMode.fromId("UNKNOWN"))
    }
}
