// Fichier de build racine : les plugins sont déclarés ici et appliqués dans chaque module.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
