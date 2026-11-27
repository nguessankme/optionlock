# Règles R8 propres à OptionLock.
# Les classes déclarées dans le manifeste (activités, service, récepteur) sont conservées automatiquement.

# Supprime les journaux de débogage dans la version publiée.
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
    public static int i(...);
}
