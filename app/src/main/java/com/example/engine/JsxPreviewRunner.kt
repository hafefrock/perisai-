package com.example.engine

import android.util.Base64
import org.json.JSONObject
import java.util.Locale

/**
 * Wraps standalone `.jsx` / `.tsx` files in an isolated HTML runner using Babel Standalone
 * and an esm.sh import map (React 18) so simple React scripts can be previewed in WebView
 * without a local Node/bundler terminal.
 *
 * Security notes:
 * - User source code is Base64-encoded before embedding so `</script>` or quotes cannot break out.
 * - File names are JSON/HTML escaped.
 * - Runtime and syntax errors are displayed natively in an error panel and logged to console.error.
 */
object JsxPreviewRunner {

    fun isHtmlFile(fileName: String): Boolean {
        val lower = fileName.lowercase(Locale.ROOT)
        return lower.endsWith(".html") || lower.endsWith(".htm") || lower.endsWith(".xhtml")
    }

    fun isJsxOrTsxFile(fileName: String): Boolean {
        val lower = fileName.lowercase(Locale.ROOT)
        return lower.endsWith(".jsx") || lower.endsWith(".tsx")
    }

    fun isSupportedLocalFile(fileName: String): Boolean =
        isHtmlFile(fileName) || isJsxOrTsxFile(fileName)

    fun buildPreviewHtml(fileName: String, sourceCode: String): String {
        val isTypeScript = fileName.lowercase(Locale.ROOT).endsWith(".tsx")
        val safeTitleHtml = escapeHtml(fileName)
        val safeNameJson = JSONObject.quote(fileName)
        val base64Source = Base64.encodeToString(
            sourceCode.toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
        val modeLabel = if (isTypeScript) "TSX" else "JSX"

        return """
<!DOCTYPE html>
<html lang="id">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$safeTitleHtml — Preview $modeLabel</title>
  <script type="importmap">
  {
    "imports": {
      "react": "https://esm.sh/react@18.3.1",
      "react/jsx-runtime": "https://esm.sh/react@18.3.1/jsx-runtime",
      "react/jsx-dev-runtime": "https://esm.sh/react@18.3.1/jsx-dev-runtime",
      "react-dom": "https://esm.sh/react-dom@18.3.1",
      "react-dom/client": "https://esm.sh/react-dom@18.3.1/client"
    }
  }
  </script>
  <style>
    :root {
      color-scheme: light dark;
      --bg: #ffffff;
      --fg: #1b1b1f;
      --muted: #666a75;
      --border: #e3e6ee;
      --err-bg: #fff1f2;
      --err-fg: #9f1239;
      --err-border: #fecdd3;
      --badge-bg: rgba(15, 23, 42, 0.06);
    }
    @media (prefers-color-scheme: dark) {
      :root {
        --bg: #14161b;
        --fg: #f1f3f8;
        --muted: #a1a7b5;
        --border: #2a2f3a;
        --err-bg: #2f1118;
        --err-fg: #fda4af;
        --err-border: #6e1f30;
        --badge-bg: rgba(255, 255, 255, 0.09);
      }
    }
    * { box-sizing: border-box; }
    html, body {
      margin: 0;
      padding: 0;
      background: var(--bg);
      color: var(--fg);
      font-family: system-ui, -apple-system, Roboto, sans-serif;
    }
    #perisai-preview-bar {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
      padding: 8px 12px;
      border-bottom: 1px solid var(--border);
      font-size: 12px;
      color: var(--muted);
    }
    #perisai-preview-bar .badge {
      padding: 2px 6px;
      border-radius: 4px;
      background: var(--badge-bg);
      color: var(--fg);
      font-weight: 600;
      letter-spacing: 0.3px;
    }
    #perisai-preview-bar .name {
      flex: 1;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    #root {
      min-height: 60vh;
      padding: 12px;
    }
    #perisai-status {
      padding: 24px 16px;
      text-align: center;
      color: var(--muted);
      font-size: 14px;
    }
    #perisai-error {
      display: none;
      margin: 12px;
      padding: 12px 14px;
      border-radius: 8px;
      border: 1px solid var(--err-border);
      background: var(--err-bg);
      color: var(--err-fg);
      font-size: 13px;
      line-height: 1.45;
      white-space: pre-wrap;
      word-break: break-word;
      font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    }
  </style>
  <script src="https://unpkg.com/@babel/standalone@7.26.4/babel.min.js" crossorigin="anonymous"></script>
</head>
<body>
  <div id="perisai-preview-bar">
    <span class="badge">$modeLabel • Eksperimental</span>
    <span class="name">$safeTitleHtml</span>
  </div>
  <div id="perisai-error"></div>
  <div id="root"><div id="perisai-status">Menyiapkan preview $modeLabel…</div></div>

  <script type="module">
    const FILE_NAME = $safeNameJson;
    const IS_TS = $isTypeScript;
    const SOURCE_B64 = "$base64Source";
    const PINNED = new Set([
      "react",
      "react/jsx-runtime",
      "react/jsx-dev-runtime",
      "react-dom",
      "react-dom/client"
    ]);

    const errorEl = document.getElementById("perisai-error");
    const statusEl = document.getElementById("perisai-status");

    function showError(title, err) {
      const detail = err && (err.stack || err.message) ? (err.stack || err.message) : String(err);
      const msg = title + "\n\n" + detail;
      console.error("[Perisai JSX]", msg);
      if (statusEl) statusEl.style.display = "none";
      errorEl.textContent = msg;
      errorEl.style.display = "block";
    }

    window.addEventListener("error", (ev) => {
      showError("Error runtime:", ev.error || ev.message || "Kesalahan tidak diketahui");
    });
    window.addEventListener("unhandledrejection", (ev) => {
      showError("Promise ditolak:", ev.reason || "Kesalahan tidak diketahui");
    });

    function decodeSource(b64) {
      const bin = atob(b64);
      const bytes = new Uint8Array(bin.length);
      for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
      return new TextDecoder("utf-8").decode(bytes);
    }

    function rewriteBareImports(code) {
      return code.replace(
        /(from\s+|import\s*\(\s*|^\s*import\s+)(['"])([^'"\s]+)\2/gm,
        (match, prefix, quote, spec) => {
          if (
            spec.startsWith("./") ||
            spec.startsWith("../") ||
            spec.startsWith("/") ||
            spec.startsWith("http://") ||
            spec.startsWith("https://") ||
            spec.startsWith("blob:") ||
            spec.startsWith("data:") ||
            PINNED.has(spec)
          ) {
            return match;
          }
          const sep = spec.includes("?") ? "&" : "?";
          return prefix + quote + "https://esm.sh/" + spec + sep + "external=react,react-dom" + quote;
        }
      );
    }

    async function boot() {
      if (!window.Babel || typeof window.Babel.transform !== "function") {
        showError(
          "Compiler JSX/TSX gagal dimuat.",
          "Pastikan koneksi internet aktif untuk memuat @babel/standalone dan React dari CDN (esm.sh / unpkg.com)."
        );
        return;
      }

      const source = decodeSource(SOURCE_B64);
      let transformed = "";
      try {
        const presets = IS_TS
          ? [["react", { runtime: "automatic" }], ["typescript", { isTSX: true, allExtensions: true }]]
          : [["react", { runtime: "automatic" }]];
        transformed = window.Babel.transform(source, {
          filename: FILE_NAME,
          presets
        }).code || "";
      } catch (compileErr) {
        showError("Gagal mengompilasi " + FILE_NAME + ":", compileErr);
        return;
      }

      const rewritten = rewriteBareImports(transformed);
      const manualMount = /\b(createRoot|ReactDOM\.render|render)\s*\(/.test(source) &&
        /document\.getElementById\s*\(/.test(source);

      const blob = new Blob([rewritten], { type: "text/javascript" });
      const blobUrl = URL.createObjectURL(blob);
      try {
        const mod = await import(blobUrl);
        if (!manualMount && mod && mod.default != null) {
          const [{ createRoot }, React] = await Promise.all([
            import("react-dom/client"),
            import("react")
          ]);
          const rootEl = document.getElementById("root");
          if (rootEl) {
            rootEl.innerHTML = "";
            const target = mod.default;
            const element = typeof target === "function"
              ? React.createElement(target)
              : target;
            createRoot(rootEl).render(element);
          }
        } else if (statusEl && document.getElementById("root").children.length === 1) {
          statusEl.textContent = "Skrip selesai dijalankan. Gunakan 'export default function App()' atau render ke #root.";
        }
      } catch (runErr) {
        showError("Error menjalankan " + FILE_NAME + ":", runErr);
      } finally {
        URL.revokeObjectURL(blobUrl);
      }
    }

    boot();
  </script>
</body>
</html>
        """.trimIndent()
    }

    private fun escapeHtml(input: String): String =
        input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
}
