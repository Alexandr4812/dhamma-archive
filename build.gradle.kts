import java.io.FileInputStream
import java.util.Properties

val ksProps = Properties()
val ksFile = rootProject.file("keystore.properties")
if (ksFile.exists()) ksProps.load(FileInputStream(ksFile))// Top-level build file — configuration common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.compose.compiler) apply false
}
