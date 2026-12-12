package app.drivereader.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

/** Clickable modifier for list rows, announced as a button. */
fun Modifier.clickableRow(onClick: () -> Unit): Modifier =
    this.clickable(role = Role.Button, onClick = onClick)
