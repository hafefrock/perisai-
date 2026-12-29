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
            var root = document.querySelector('article')
                || document.querySelector('[role="main"]')
                || document.querySelector('main')
                || document.body;
            var heading = document.querySelector('article h1, main h1, h1');
            var title = cleanText(heading) || document.title || '';
            var bylineEl = document.querySelector('meta[name="author"], [rel="author"], .author, .byline');
            var byline = bylineEl ? (bylineEl.content || cleanText(bylineEl)) : '';
            var nodes = root ? root.querySelectorAll('h2, h3, p, blockquote, li') : [];
            var seen = {};
            var blocks = [];
            for (var i = 0; i < nodes.length && blocks.length < 180; i++) {
                var n = nodes[i];
                var tag = (n.tagName || '').toLowerCase();
                if (n.closest('nav, header, footer, aside, form, script, style, .sidebar, .menu, .ad, .ads')) continue;
                var txt = cleanText(n);
                var minLen = (tag === 'h2' || tag === 'h3') ? 4 : 30;
                if (txt.length < minLen) continue;
                if (seen[txt]) continue;
                seen[txt] = true;
                blocks.push({ type: tag, text: txt });
            }
            return JSON.stringify({ title: title, byline: byline, blocks: blocks });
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
