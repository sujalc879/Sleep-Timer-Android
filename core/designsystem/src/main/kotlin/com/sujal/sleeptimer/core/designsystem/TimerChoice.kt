package com.sujal.sleeptimer.core.designsystem

/** [shortLabel] replaces [label] on every button of a group when one of the labels would need a second line. */
data class TimerChoice(
    val label: String,
    val value: Int,
    val description: String = label,
    val shortLabel: String = label,
)
