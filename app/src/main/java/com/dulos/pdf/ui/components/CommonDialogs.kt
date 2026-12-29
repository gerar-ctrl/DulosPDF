package com.dulos.pdf.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dulos.pdf.BuildConfig
import com.dulos.pdf.ui.theme.LocalDulosColors

/**
 * Confirmation dialog shown whenever the user taps the top-right "X" button
 * or backs out of the main Library screen.
 */
@Composable
fun ExitConfirmationDialog(
    showReturnToLibraryOption: Boolean = false,
    onDismiss: () -> Unit,
    onReturnToLibrary: (() -> Unit)? = null,
    onConfirmExitApp: () -> Unit
) {
    val extra = LocalDulosColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                contentDescription = null,
                tint = extra.accent
            )
        },
        title = {
            Text(
                text = "¿Deseas salir de Dulos PDF?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (showReturnToLibraryOption) {
                        "Puedes cerrar este documento para volver a tu biblioteca local o salir completamente de la aplicación."
                    } else {
                        "Tu progreso de lectura y tus preferencias de tipografía quedan guardados automáticamente en el dispositivo."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (showReturnToLibraryOption && onReturnToLibrary != null) {
                    OutlinedButton(
                        onClick = onReturnToLibrary,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cerrar documento y volver a la biblioteca")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmExitApp,
                colors = ButtonDefaults.buttonColors(containerColor = extra.accent),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Salir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun AboutDulosDialog(
    onDismiss: () -> Unit
) {
    val extra = LocalDulosColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AutoStories,
                contentDescription = null,
                tint = extra.accent,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Dulos PDF",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Versión ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Lector de PDF moderno, rápido, ligero y 100% offline con Modo Lectura / Reflujo adaptable para leer cómodamente en el celular sin zoom horizontal.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Surface(
                    color = extra.accentContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OfflinePin,
                            contentDescription = null,
                            tint = extra.onAccentContainer
                        )
                        Text(
                            text = "Privacidad total: funciona 100% en tu dispositivo, sin internet ni nube.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extra.onAccentContainer
                        )
                    }
                }

                HorizontalDivider(color = extra.subtleBorder)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = extra.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Diseñado por Gerardo Velázquez 2026",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = extra.accent)
            ) {
                Text("Entendido")
            }
        }
    )
}
