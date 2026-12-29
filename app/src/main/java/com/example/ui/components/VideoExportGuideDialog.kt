package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalPerisaiExtras

const val PERISAI_EXPORT_JS_SNIPPET = """async function exportVideo(canvas, totalFrames, fps = 30) {
  if (!window.PerisaiVideo || !window.PerisaiVideo.isAvailable()) {
    alert("Buka file lokal / localhost di Perisai.");
    return;
  }

  const ok = window.PerisaiVideo.begin(
    canvas.width,
    canvas.height,
    fps,
    "hasil_video.mp4"
  );
  if (!ok) return;

  for (let i = 0; i < totalFrames; i++) {
    drawFrame(i); // fungsi gambar animasi di canvas
    window.PerisaiVideo.addFrame(canvas.toDataURL("image/jpeg", 0.92));
    await new Promise(r => setTimeout(r, 0));
  }

  window.PerisaiVideo.finish();
}

window.addEventListener("perisai:video-done", (e) => {
  console.log(e.detail); // { ok, fileName, frames, error? }
});"""

const val PERISAI_EXPORT_DEMO_HTML = """<!DOCTYPE html>
<html lang="id">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Demo Ekspor MP4 - Perisai</title>
  <style>
    body {
      margin: 0;
      min-height: 100vh;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      gap: 16px;
      background: #0f172a;
      color: #f8fafc;
      font-family: system-ui, sans-serif;
    }
    canvas {
      border-radius: 12px;
      border: 1px solid #334155;
      max-width: 90vw;
      height: auto;
    }
    button {
      padding: 12px 24px;
      border: 0;
      border-radius: 8px;
      background: #2563eb;
      color: #fff;
      font-size: 15px;
      font-weight: 600;
    }
  </style>
</head>
<body>
  <canvas id="stage" width="720" height="720"></canvas>
  <button id="exportBtn">Ekspor 90 Frame ke MP4</button>
  <p id="status">Siap.</p>

  <script>
    const canvas = document.getElementById("stage");
    const ctx = canvas.getContext("2d");
    const statusEl = document.getElementById("status");
    const totalFrames = 90;
    const fps = 30;

    function drawFrame(i) {
      const t = i / totalFrames;
      ctx.fillStyle = "#0f172a";
      ctx.fillRect(0, 0, canvas.width, canvas.height);

      const angle = t * Math.PI * 2;
      const x = 360 + Math.cos(angle) * 180;
      const y = 360 + Math.sin(angle) * 180;

      ctx.beginPath();
      ctx.arc(x, y, 56, 0, Math.PI * 2);
      ctx.fillStyle = "#38bdf8";
      ctx.fill();

      ctx.fillStyle = "#ffffff";
      ctx.font = "bold 40px system-ui, sans-serif";
      ctx.textAlign = "center";
      ctx.fillText("Frame " + (i + 1) + " / " + totalFrames, 360, 372);
    }

    drawFrame(0);

    window.addEventListener("perisai:video-done", (e) => {
      if (e.detail && e.detail.ok) {
        statusEl.textContent = "Selesai! Tersimpan: " + e.detail.fileName;
      } else {
        statusEl.textContent = "Gagal / dibatalkan.";
      }
    });

    document.getElementById("exportBtn").addEventListener("click", async () => {
      if (!window.PerisaiVideo || !window.PerisaiVideo.isAvailable()) {
        statusEl.textContent = "Buka file ini lewat Perisai (File HTML Lokal).";
        return;
      }
      statusEl.textContent = "Mengekspor...";
      const ok = window.PerisaiVideo.begin(canvas.width, canvas.height, fps, "demo_perisai.mp4");
      if (!ok) {
        statusEl.textContent = "Gagal memulai ekspor.";
        return;
      }
      for (let i = 0; i < totalFrames; i++) {
        drawFrame(i);
        window.PerisaiVideo.addFrame(canvas.toDataURL("image/jpeg", 0.92));
        await new Promise((r) => setTimeout(r, 0));
      }
      window.PerisaiVideo.finish();
    });
  </script>
</body>
</html>
"""

@Composable
fun VideoExportGuideDialog(
    selectedAudioName: String? = null,
    onPickAudioTrack: () -> Unit = {},
    onClearAudioTrack: () -> Unit = {},
    onCopySnippet: () -> Unit,
    onSaveDemoHtml: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalPerisaiExtras.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(10.dp),
        title = { Text("Panduan Ekspor MP4") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Gunakan bridge native window.PerisaiVideo (aktif khusus di file lokal & localhost) untuk merakit frame <canvas> menjadi MP4 di Galeri.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, extras.cardBorder, RoundedCornerShape(8.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = PERISAI_EXPORT_JS_SNIPPET,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "Metode lain: PerisaiVideo.cancel() & PerisaiVideo.getFrameCount().",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FluentCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Audio Latar (.m4a/AAC)",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = selectedAudioName ?: "Opsional • dipotong sesuai durasi video",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selectedAudioName != null) {
                            IconButton(
                                onClick = onClearAudioTrack,
                                modifier = Modifier.testTag("clear_export_audio_button")
                            ) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Hapus audio latar",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            TextButton(
                                onClick = onPickAudioTrack,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("pick_export_audio_button")
                            ) {
                                Text("Pilih")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onCopySnippet,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_export_snippet_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Salin Kode", maxLines = 1)
                    }
                    Button(
                        onClick = onSaveDemoHtml,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_demo_html_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan Demo", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, shape = RoundedCornerShape(6.dp)) {
                Text("Tutup")
            }
        }
    )
}
