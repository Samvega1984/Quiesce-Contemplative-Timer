# R8 optimization and obfuscation rules for Quiesce — Contemplative Timer
# Keep rules are intentionally minimal so R8 achieves high DEX obfuscation
# and shrinking while preserving all Android, Room, DataStore, and Health Connect
# entry points (covered by AAPT2 and library consumer rules).

# Preserve line numbers for Play Console deobfuscated crash stack traces
# while hiding original source file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Kotlin metadata annotations required by Compose and Coroutines
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault

# Keep full code shrinking, resource shrinking, and obfuscation while skipping
# multi-minute whole-program bytecode optimization passes that cause cold release
# bundle builds to time out.
-dontoptimize
