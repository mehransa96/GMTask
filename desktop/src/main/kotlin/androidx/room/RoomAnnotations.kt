package androidx.room

// Compile-time stand-ins for the Room annotations on the entities shared with the Android app.
// The desktop app stores rows itself (DesktopStore) and never reads these; declaring them here
// keeps the desktop build independent of Google's Maven repository.
@Target(AnnotationTarget.CLASS)
annotation class Entity(val tableName: String = "", val indices: Array<Index> = [], val primaryKeys: Array<String> = [])

@Target(AnnotationTarget.FIELD, AnnotationTarget.PROPERTY, AnnotationTarget.VALUE_PARAMETER)
annotation class PrimaryKey(val autoGenerate: Boolean = false)

@Target(AnnotationTarget.FIELD, AnnotationTarget.PROPERTY, AnnotationTarget.VALUE_PARAMETER)
annotation class ColumnInfo(val name: String = "", val defaultValue: String = "")

annotation class Index(val value: Array<String> = [], val unique: Boolean = false)
