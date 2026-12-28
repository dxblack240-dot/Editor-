# ── R8/ProGuard rules untuk Editor ──────────────────────────────────────────
# Dihasilkan dari android-proguard-helper (scan + template) lalu dikoreksi manual.
# Komponen manifest (MainActivity, ExportService) otomatis di-keep oleh AAPT2.

# Stack trace tetap terbaca di laporan crash (cocokkan dengan mapping.txt)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,*Annotation*

# ── JNI whisper.cpp (WhisperPipeline.kt) ────────────────────────────────────
# Nama method native harus cocok dengan simbol di libwhisper_jni.so
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
-keep class com.contoh.editor.media.WhisperNative { *; }
# WhisperSegment dibuat dari sisi native (via konstruktor) -> jangan di-rename/dihapus
-keep class com.contoh.editor.media.WhisperSegment { <init>(...); *; }

# ── Enum (valueOf/values dipakai lewat key string di Room/serialisasi) ──────
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ── Room (kode dihasilkan KSP; entity/DAO dipertahankan oleh consumer rules) ─
-dontwarn androidx.room.paging.**

# ── Coroutines / ML Kit / Media3 / MediaPipe ────────────────────────────────
-dontwarn kotlinx.coroutines.debug.**
-dontwarn javax.lang.model.**
-dontwarn com.google.auto.value.**
-dontwarn autovalue.shaded.**
