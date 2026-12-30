# Preserve 7-Zip-JBinding JNI classes, native hooks, and callbacks
-keep class net.sf.sevenzipjbinding.** { *; }
-keep interface net.sf.sevenzipjbinding.** { *; }
-keep class * implements net.sf.sevenzipjbinding.IArchiveOpenCallback { *; }
-keep class * implements net.sf.sevenzipjbinding.IArchiveExtractCallback { *; }
-keep class * implements net.sf.sevenzipjbinding.IOutCreateCallback { *; }
-keep class * implements net.sf.sevenzipjbinding.ICryptoGetTextPassword { *; }
-keep class * implements net.sf.sevenzipjbinding.ISequentialInStream { *; }
-keep class * implements net.sf.sevenzipjbinding.ISequentialOutStream { *; }
-keep class * implements net.sf.sevenzipjbinding.IInStream { *; }
-keep class * implements net.sf.sevenzipjbinding.IOutStream { *; }

# Keep USB Vault crypto engine callback inner classes
-keep class com.usbvault.app.core.crypto.SevenZipEngine** { *; }

# Keep Room entities & DAOs
-keep class com.usbvault.app.data.local.** { *; }
