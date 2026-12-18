package com.miva.admin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The announcements' formatted text: what the editor makes is kept, anything unsafe is removed. */
class RichTextTest {

    @Test
    void keepsTheEditorsFormatting() {
        String html = "<h3>Open house</h3><p><strong>Free</strong> <em>trial</em> <u>class</u><br>Saturday</p>"
                + "<ul><li><p>Bachata</p></li></ul><ol><li><p>Salsa</p></li></ol>"
                + "<p><a href=\"/#classes\">See classes</a> or <a href=\"mailto:info@example.com\">write</a></p>";

        assertThat(RichText.clean(html)).isEqualTo(html);
    }

    @Test
    void linksToOtherWebsitesOpenInANewTab() {
        assertThat(RichText.clean("<p><a href=\"https://example.com/x\" onclick=\"x()\">Go</a></p>"))
                .isEqualTo("<p><a href=\"https://example.com/x\" target=\"_blank\" rel=\"noopener noreferrer\">Go</a></p>");
    }

    @Test
    void removesAnythingUnsafe() {
        String cleaned = RichText.clean("<p onmouseover=\"steal()\" style=\"color:red\">Hi"
                + "<script>alert(1)</script><img src=x onerror=alert(1)>"
                + "<a href=\"javascript:alert(1)\">click</a><iframe src=\"https://evil.example\"></iframe></p>");

        assertThat(cleaned).isEqualTo("<p>Hi<a>click</a></p>");
    }

    @Test
    void keepsTheMoreFormattingOptions() {
        String html = "<h2 style=\"text-align: left\">Big news</h2><p style=\"text-align: right\"><s>old</s> "
                + "<span style=\"color: #e8c872\">gold</span> <mark style=\"background-color: #78831e\">marked</mark></p>"
                + "<blockquote><p>A quote</p></blockquote><hr>";

        assertThat(RichText.clean(html)).isEqualTo(html);
    }

    @Test
    void editorsOwnColorMarkupIsTidied() {
        // TipTap's highlight adds data-color and "color: inherit"; pasted text may give rgb() and capitals
        assertThat(RichText.clean("<p><mark data-color=\"#78831e\" style=\"background-color: #78831E; color: inherit\">"
                + "x</mark> <span style=\"color: rgb(255, 138, 128)\">y</span></p>"))
                .isEqualTo("<p><mark style=\"background-color: #78831e\">x</mark> <span style=\"color: #ff8a80\">y</span></p>");
    }

    @Test
    void onlyThePalettesColorsAndPlainAlignmentSurvive() {
        String cleaned = RichText.clean("<p style=\"text-align: center; position: fixed; background: url(x)\">"
                + "<span style=\"color: #123456; font-size: 90px\">off-palette</span> "
                + "<mark style=\"background-color: red\">bad</mark> "
                + "<span style=\"color: #f6f1e8; background-image: url(javascript:x)\">ok</span></p>"
                + "<li style=\"text-align: center\">x</li>");

        assertThat(cleaned).isEqualTo("<p style=\"text-align: center\">off-palette bad "
                + "<span style=\"color: #f6f1e8\">ok</span></p><li>x</li>");
    }

    @Test
    void emptyEditorMeansNoText() {
        assertThat(RichText.clean("<p></p>")).isNull();
        assertThat(RichText.clean("<p> <br></p>")).isNull();
        assertThat(RichText.clean(null)).isNull();
    }
}
