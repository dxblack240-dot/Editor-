# ❌ Build GAGAL

**Task gagal:** `:app:compileDebugUnitTestKotlin`

## Error kode Kotlin (2)

| File | Baris | Masalah | Saran |
|---|---|---|---|
| `app/src/test/java/com/contoh/editor/domain/JedagJedugAndDeleteTest.kt` | 6:27 | Unresolved reference 'test'. | Library test belum ada: tambahkan `testImplementation(kotlinx-coroutines-test)` di app/build.gradle.kts. |
| `app/src/test/java/com/contoh/editor/domain/JedagJedugAndDeleteTest.kt` | 17:35 | Suspend function 'suspend fun save(project: Project): Unit' can only be called from a coroutine or another suspend function. | Fungsi suspend dipanggil di luar coroutine. Di test, bungkus dengan `runTest { ... }`. |

**Cara memperbaiki:** klik anotasi merah di atas run (langsung ke baris kode), atau buka artifact `build-log` untuk log lengkap.
