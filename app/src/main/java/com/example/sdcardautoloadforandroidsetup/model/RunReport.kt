package com.example.sdcardautoloadforandroidsetup.model

/** DONE: ran. CHECKED: ran and the result was seen. NOT_CHECKED: ran, nothing to look at. The rest say why not. */
enum class RunStatus { DONE, CHECKED, SKIPPED, LEFT_ALONE, FAILED, NOT_CHECKED }

/** What one part of a run did for one app. */
data class RunResult(val app: String, val pkg: String, val part: String, val status: RunStatus, val note: String = "")

/** Something left for the user after a run ([pkg] "" = nothing to open). */
data class TodoItem(val app: String, val pkg: String, val text: String)
