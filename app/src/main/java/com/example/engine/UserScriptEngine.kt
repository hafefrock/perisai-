package com.example.engine

import android.net.Uri
import com.example.data.local.UserScriptEntry
import org.json.JSONArray
import org.json.JSONObject

object UserScriptEngine {

    /**
     * Checks whether a userscript hostPattern matches the given page URL.
     * Supports:
     *  - "*" or blank (matches all http/https/local pages)
     *  - comma-separated patterns (e.g. "example.com, *.github.com")
     *  - exact host match (e.g. "perisai.localhost", "example.com")
     *  - wildcard prefix ("*.example.com") or subdomain suffix ("example.com" matches "m.example.com")
     */
    fun matches(patternRaw: String, url: String): Boolean {
        if (url.isBlank() || url == "about:blank" || url.startsWith("perisai://")) return false
        val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
            .removePrefix("www.")
        if (host.isBlank()) return false

        val patternList = patternRaw
            .split(',', '\n', ';')
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        if (patternList.isEmpty()) return true

        return patternList.any { raw ->
            val p = raw
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
                .substringBefore(':')
                .removePrefix("www.")
                .trim()
            when {
                p == "*" || p == "*.*" -> true
                p == "lokal" || p == "local" -> UrlSafety.isLocalHost(host)
                p.startsWith("*.") -> {
                    val base = p.removePrefix("*.")
                    host == base || host.endsWith(".$base")
                }
                else -> host == p || host.endsWith(".$p")
            }
        }
    }

    fun matchingScripts(scripts: List<UserScriptEntry>, url: String): List<UserScriptEntry> {
        if (scripts.isEmpty()) return emptyList()
        return scripts.filter { it.enabled && it.code.isNotBlank() && matches(it.hostPattern, url) }
    }

    /**
     * Wraps a single JS or CSS userscript into a safe self-executing JavaScript string
     * for WebView.evaluateJavascript().
     */
    fun buildInjectionJs(script: UserScriptEntry): String {
        val label = JSONObject.quote(script.name)
        return if (script.scriptType.equals("CSS", ignoreCase = true)) {
            val styleId = JSONObject.quote("perisai-user-css-${script.id}")
            val cssJson = JSONObject.quote(script.code)
            """
            (function(){
              try {
                var id = $styleId;
                var existing = document.getElementById(id);
                if (!existing) {
                  existing = document.createElement('style');
                  existing.id = id;
                  existing.setAttribute('data-perisai-script', $label);
                  (document.head || document.documentElement).appendChild(existing);
                }
                existing.textContent = $cssJson;
              } catch (e) {
                console.error('[Perisai CSS] ' + $label + ':', e);
              }
            })();
            """.trimIndent()
        } else {
            """
            (function(){
              try {
                ${script.code}
              } catch (e) {
                console.error('[Perisai JS] ' + $label + ':', e);
              }
            })();
            """.trimIndent()
        }
    }

    fun exportToJson(scripts: List<UserScriptEntry>): String {
        val root = JSONObject()
        root.put("format", "perisai-userscripts")
        root.put("version", 1)
        val arr = JSONArray()
        scripts.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("name", s.name)
                    put("hostPattern", s.hostPattern)
                    put("scriptType", if (s.scriptType.equals("CSS", ignoreCase = true)) "CSS" else "JS")
                    put("code", s.code)
                    put("enabled", s.enabled)
                }
            )
        }
        root.put("scripts", arr)
        return root.toString(2)
    }

    fun importFromJson(rawJson: String): Result<List<UserScriptEntry>> = runCatching {
        val trimmed = rawJson.trim()
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val obj = JSONObject(trimmed)
            obj.getJSONArray("scripts")
        }
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val code = item.optString("code", "").trim()
                if (code.isEmpty()) continue
                add(
                    UserScriptEntry(
                        name = item.optString("name", "Skrip #${i + 1}").trim().ifBlank { "Skrip #${i + 1}" },
                        hostPattern = item.optString("hostPattern", "*").trim().ifBlank { "*" },
                        scriptType = if (item.optString("scriptType", "JS").equals("CSS", ignoreCase = true)) "CSS" else "JS",
                        code = code,
                        enabled = item.optBoolean("enabled", true)
                    )
                )
            }
        }
    }
}
