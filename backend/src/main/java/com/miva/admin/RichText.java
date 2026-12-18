package com.miva.admin;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;

/**
 * Formatted text typed in the admin page's editor (an announcement's text), cleaned before it is saved, so
 * the website can show it as HTML safely. Only what the editor's toolbar makes survives:
 * <ul>
 *   <li>paragraphs, line breaks, headings (h2, h3), quotes, divider lines, bulleted and numbered lists;</li>
 *   <li>bold, italic, underline, strikethrough;</li>
 *   <li>links to a page of this website ("/…", "#…"), http(s):// or mailto: (other websites open in a new tab);</li>
 *   <li>text colors and highlights from the site's palette only (TEXT_COLORS, HIGHLIGHTS), and left / center /
 *       right alignment of paragraphs and headings. No other style survives.</li>
 * </ul>
 * Everything else (scripts, other styles, event handlers, javascript: links, images, other tags) is removed.
 * The palettes are the editor's swatches in frontend/src/admin/richTextPalette.ts: change both together.
 */
public final class RichText {

    /** Text colors, readable on the slides' dark olive. */
    static final Set<String> TEXT_COLORS = Set.of("#f6f1e8", "#ffffff", "#c5d16a", "#e8c872", "#ff8a80");
    /** Highlight (background) colors, with the slides' light text on top. */
    static final Set<String> HIGHLIGHTS = Set.of("#78831e", "#8c2f28", "#6b5a1e");
    private static final Set<String> ALIGNMENTS = Set.of("left", "center", "right");

    private static final Safelist ALLOWED = new Safelist()
            .addTags("p", "br", "strong", "b", "em", "i", "u", "s", "h2", "h3", "ul", "ol", "li", "a",
                    "blockquote", "hr", "span", "mark")
            .addAttributes("a", "href")
            .addAttributes("span", "style")
            .addAttributes("mark", "style")
            .addAttributes("p", "style")
            .addAttributes("h2", "style")
            .addAttributes("h3", "style")
            .addProtocols("a", "href", "http", "https", "mailto")
            .preserveRelativeLinks(true);

    /** Only used to judge relative links ("/#classes"); never part of the result. */
    private static final String BASE = "https://website.invalid/";

    private static final Pattern RGB = Pattern.compile("rgba?\\(\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*(?:,\\s*1(?:\\.0*)?\\s*)?\\)");

    private RichText() {
    }

    /** The cleaned HTML, or null when there is no text left (e.g. the editor's empty "<p></p>"). */
    public static String clean(String html) {
        if (html == null || html.isBlank()) {
            return null;
        }
        String safe = Jsoup.clean(html, BASE, ALLOWED, new Document.OutputSettings().prettyPrint(false));
        Document doc = Jsoup.parseBodyFragment(safe, BASE);
        if (doc.body().text().isBlank()) {
            return null;
        }
        for (Element link : doc.select("a[href]")) {
            String href = link.attr("href");
            if (href.startsWith(BASE)) {
                // preserveRelativeLinks keeps "/x" as typed, but be sure no base address leaks out
                link.attr("href", href.substring(BASE.length() - 1));
            }
            if (href.startsWith("http://") || href.startsWith("https://")) {
                link.attr("target", "_blank").attr("rel", "noopener noreferrer");
            }
        }
        for (Element e : doc.select("[style]")) {
            Map<String, String> kept = allowedStyle(e.tagName(), e.attr("style"));
            if (kept.isEmpty()) {
                e.removeAttr("style");
            } else {
                StringBuilder style = new StringBuilder();
                kept.forEach((property, value) -> style.append(style.isEmpty() ? "" : "; ")
                        .append(property).append(": ").append(value));
                e.attr("style", style.toString());
            }
        }
        // A color span or highlight whose color wasn't allowed: keep its words, drop the wrapper
        doc.select("span:not([style]), mark:not([style])").unwrap();
        doc.outputSettings().prettyPrint(false);
        return doc.body().html();
    }

    /** The style properties this tag may keep, with their values, from the palette only. */
    private static Map<String, String> allowedStyle(String tag, String style) {
        Map<String, String> kept = new LinkedHashMap<>();
        for (String declaration : style.split(";")) {
            int colon = declaration.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String property = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = declaration.substring(colon + 1).trim().toLowerCase(Locale.ROOT);
            switch (tag) {
                case "span" -> {
                    if (property.equals("color") && TEXT_COLORS.contains(hex(value))) {
                        kept.put("color", hex(value));
                    }
                }
                case "mark" -> {
                    if (property.equals("background-color") && HIGHLIGHTS.contains(hex(value))) {
                        kept.put("background-color", hex(value));
                    }
                }
                case "p", "h2", "h3" -> {
                    if (property.equals("text-align") && ALIGNMENTS.contains(value)) {
                        kept.put("text-align", value);
                    }
                }
                default -> {
                }
            }
        }
        return kept;
    }

    /** "#F6F1E8" or "rgb(246, 241, 232)" -> "#f6f1e8"; anything else unchanged (and then not allowed). */
    private static String hex(String color) {
        Matcher rgb = RGB.matcher(color);
        if (rgb.matches()) {
            int r = Integer.parseInt(rgb.group(1));
            int g = Integer.parseInt(rgb.group(2));
            int b = Integer.parseInt(rgb.group(3));
            if (r <= 255 && g <= 255 && b <= 255) {
                return String.format("#%02x%02x%02x", r, g, b);
            }
        }
        return color;
    }
}
