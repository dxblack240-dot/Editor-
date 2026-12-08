# ❌ Build GAGAL

**Task gagal:** `:app:compileDebugKotlin`

## Error kode Kotlin (1)

| File | Baris | Masalah | Saran |
|---|---|---|---|
| `app/src/main/java/com/contoh/editor/media/ExportManager.kt` | 142:34 | 'when' expression must be exhaustive. Add the 'BOLD_DISPLAY', 'EDITORIAL_ITALIC', 'CURSIVE' branches or an 'else' branch. | Ada `when` yang belum mencakup semua entri enum/sealed class. Tambahkan cabang yang disebut di pesan, atau `else ->`. |

## Penyebab dari Gradle
> Execution failed for task ':app:compileDebugKotlin'. > A failure occurred while executing org.jetbrains.kotlin.compilerRunner.GradleCompilerRunnerWithWorkers$GradleKotlinCompilerWorkAction

**Cara memperbaiki:** klik anotasi merah di atas run (langsung ke baris kode), atau buka artifact `build-log` untuk log lengkap.
