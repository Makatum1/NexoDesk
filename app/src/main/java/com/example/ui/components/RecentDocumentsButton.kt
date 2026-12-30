package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.RecentDocumentEntry
import com.example.data.RecentItemKind
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.ImpressAmber
import com.example.ui.theme.NexoOrange
import com.example.ui.theme.PdfRed
import com.example.ui.theme.WriterBlue

@Composable
fun RecentDocumentsActionButton(
    recentDocuments: List<RecentDocumentEntry>,
    currentItemId: String?,
    currentItemKind: RecentItemKind?,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    compactSize: Boolean = false,
    testTag: String = "header_recent_documents_button",
    onSelectRecent: (RecentDocumentEntry) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier
                .then(if (compactSize) Modifier.size(36.dp) else Modifier)
                .testTag(testTag)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_recent_history),
                contentDescription = "Documentos recientes",
                tint = iconTint,
                modifier = Modifier.size(if (compactSize) 20.dp else 22.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            if (recentDocuments.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("Sin documentos recientes") },
                    enabled = false,
                    onClick = { expanded = false }
                )
            } else {
                recentDocuments.take(3).forEach { entry ->
                    val isCurrent = entry.id == currentItemId && entry.kind == currentItemKind
                    val (entryIcon, entryTint, typeLabel) = when {
                        entry.kind == RecentItemKind.NOTE -> Triple(
                            Icons.AutoMirrored.Filled.StickyNote2,
                            NexoOrange,
                            "Nota"
                        )
                        entry.formatExtension.equals("pdf", ignoreCase = true) -> Triple(
                            Icons.Filled.PictureAsPdf,
                            PdfRed,
                            "PDF"
                        )
                        entry.moduleName == "CALC" -> Triple(
                            Icons.Filled.TableChart,
                            CalcGreen,
                            entry.formatExtension?.uppercase() ?: "CALC"
                        )
                        entry.moduleName == "IMPRESS" -> Triple(
                            Icons.Filled.Slideshow,
                            ImpressAmber,
                            entry.formatExtension?.uppercase() ?: "IMPRESS"
                        )
                        else -> Triple(
                            Icons.Filled.Description,
                            WriterBlue,
                            entry.formatExtension?.uppercase() ?: "DOC"
                        )
                    }
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = entryIcon,
                                contentDescription = null,
                                tint = entryTint,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        text = {
                            Column {
                                Text(
                                    text = entry.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrent) accentColor else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = typeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        trailingIcon = if (isCurrent) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Abierto actualmente",
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            expanded = false
                            if (!isCurrent) {
                                onSelectRecent(entry)
                            }
                        }
                    )
                }
            }
        }
    }
}
