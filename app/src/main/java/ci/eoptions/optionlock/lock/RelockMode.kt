package ci.eoptions.optionlock.lock

/** Fréquence de re-verrouillage d'une application déverrouillée (RF-09). */
enum class RelockMode(val graceMillis: Long?) {
    /** Re-verrouillage dès que l'utilisateur quitte l'application. */
    IMMEDIATE(0L),

    /** L'application reste déverrouillée jusqu'à l'extinction de l'écran. */
    SCREEN_OFF(null),
    AFTER_1_MIN(60_000L),
    AFTER_5_MIN(5 * 60_000L),
    AFTER_15_MIN(15 * 60_000L),
}
