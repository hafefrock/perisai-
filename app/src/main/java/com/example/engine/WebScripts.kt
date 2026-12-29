package com.example.engine

/**
 * Static constant scripts evaluated inside WebView without interpolating any external input.
 */
object WebScripts {

    /**
     * Extracts plain-text article title, byline, and paragraphs as JSON so Jetpack Compose
     * can render Reader Mode natively with zero raw HTML injection.
     */
    const val READER_MODE_EXTRACT_JS: String = """
        (function() {
            function cleanText(el) {
                if (!el) return '';
                return (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
            }
            function isJunk(el) {
                return !!el.closest('nav, header, footer, aside, form, script, style, noscript, .sidebar, .menu, .ad, .ads, .comments, #comments, .share, .related');
            }
            // Readability-inspired container scoring
            var root = document.querySelector('article') || document.querySelector('[role="main"]') || document.querySelector('main');
            if (!root) {
                var candidates = document.querySelectorAll('div, section');
                var bestScore = 0;
                for (var c = 0; c < candidates.length; c++) {
                    var el = candidates[c];
                    if (isJunk(el)) continue;
                    var ps = el.querySelectorAll('p');
                    if (ps.length < 2) continue;
                    var txtLen = 0;
                    for (var k = 0; k < ps.length; k++) txtLen += cleanText(ps[k]).length;
                    var score = ps.length * 15 + Math.min(txtLen / 20, 300);
                    if (score > bestScore) {
                        bestScore = score;
                        root = el;
                    }
                }
            }
            if (!root) root = document.body;

            var heading = document.querySelector('article h1, main h1, h1');
            var title = cleanText(heading) || document.title || '';
            var bylineEl = document.querySelector('meta[name="author"], [rel="author"], .author, .byline');
            var byline = bylineEl ? (bylineEl.content || cleanText(bylineEl)) : '';

            var nodes = root ? root.querySelectorAll('h2, h3, p, blockquote, li, table, img') : [];
            var seen = {};
            var blocks = [];
            var wordCount = 0;
            for (var i = 0; i < nodes.length && blocks.length < 220; i++) {
                var n = nodes[i];
                var tag = (n.tagName || '').toLowerCase();
                if (isJunk(n)) continue;

                if (tag === 'img') {
                    var rawSrc = n.currentSrc || n.getAttribute('src') || '';
                    if (!rawSrc || rawSrc.indexOf('data:') === 0) continue;
                    var absUrl = '';
                    try { absUrl = new URL(rawSrc, location.href).href; } catch (e) { continue; }
                    if (absUrl.indexOf('http://') !== 0 && absUrl.indexOf('https://') !== 0) continue;
                    var w = n.naturalWidth || n.width || 0;
                    if (w > 0 && w < 180) continue;
                    if (seen[absUrl]) continue;
                    seen[absUrl] = true;
                    blocks.push({ type: 'img', text: cleanText(n.alt ? { innerText: n.alt } : null), imageUrl: absUrl });
                    continue;
                }

                if (tag === 'table') {
                    var trs = n.querySelectorAll('tr');
                    var rows = [];
                    for (var r = 0; r < trs.length && r < 25; r++) {
                        var cells = trs[r].querySelectorAll('th, td');
                        var rowVals = [];
                        for (var td = 0; td < cells.length && td < 8; td++) {
                            rowVals.push(cleanText(cells[td]).slice(0, 120));
                        }
                        if (rowVals.length > 0 && rowVals.join('').length > 0) rows.push(rowVals);
                    }
                    if (rows.length >= 2) {
                        blocks.push({ type: 'table', text: '', rows: rows });
                    }
                    continue;
                }

                if (n.closest('table')) continue;
                var txt = cleanText(n);
                var minLen = (tag === 'h2' || tag === 'h3') ? 3 : 24;
                if (txt.length < minLen) continue;
                if (seen[txt]) continue;
                seen[txt] = true;
                wordCount += txt.split(/\s+/).length;
                blocks.push({ type: tag, text: txt });
            }
            var readingMinutes = Math.max(1, Math.round(wordCount / 200));
            return JSON.stringify({ title: title, byline: byline, readingMinutes: readingMinutes, blocks: blocks });
        })();
    """

    /**
     * Lightweight dark CSS overlay applied when Force Dark Web is enabled on devices/sites
     * where native algorithmic darkening isn't active.
     */
    const val FORCE_DARK_ENABLE_JS: String = """
        (function() {
            if (document.getElementById('perisai-force-dark')) return;
            var style = document.createElement('style');
            style.id = 'perisai-force-dark';
            style.textContent = 'html { filter: invert(0.92) hue-rotate(180deg) !important; background: #11141a !important; } '
                + 'img, video, picture, canvas, svg, [style*="background-image"] { filter: invert(1) hue-rotate(180deg) !important; }';
            (document.head || document.documentElement).appendChild(style);
        })();
    """

    const val FORCE_DARK_DISABLE_JS: String = """
        (function() {
            var el = document.getElementById('perisai-force-dark');
            if (el) el.remove();
        })();
    """

    /**
     * Exposes navigator.globalPrivacyControl = true safely without throwing on repeat evaluations.
     */
    const val GPC_ENABLE_JS: String = """
        (function() {
            try {
                if (navigator.globalPrivacyControl === true) return;
                Object.defineProperty(Navigator.prototype, 'globalPrivacyControl', {
                    get: function() { return true; },
                    configurable: true
                });
            } catch (e) {}
        })();
    """
}
