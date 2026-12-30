package com.franklinharper.wordle.deck

/**
 * A review page showing every card exactly as Anki
 * will render it: each note's front and back HTML
 * verbatim, in a phone-width column, numbered in deck
 * order with the card's role alongside — so a card can
 * be referred to by number ("#37") for corrections.
 * The page's own CSS styles only the review chrome
 * (numbering, labels, separators); the card HTML is
 * untouched.
 */
fun deckHtml(notes: List<DeckNote>): String {
    val out = StringBuilder()
    out.appendLine("<!DOCTYPE html>")
    out.appendLine("<html><head><meta charset=\"utf-8\">")
    out.appendLine(
        """<meta name="viewport" """ +
            """content="width=device-width, initial-scale=1">""",
    )
    out.appendLine("<title>Wordle deck — review</title>")
    out.appendLine(
        "<style>" +
            "body { font-family: sans-serif; margin: 0; " +
            "background: #f4f4f4; }" +
            ".card { background: #ffffff; max-width: 480px; " +
            "margin: 18px auto; padding: 10px 12px 14px; " +
            "border: 1px solid #cccccc; border-radius: 8px; }" +
            ".head { font-size: 13px; color: #666666; " +
            "margin-bottom: 8px; }" +
            ".side { font-size: 11px; letter-spacing: 1px; " +
            "color: #999999; margin: 10px 0 4px; }" +
            "h1 { font-size: 18px; text-align: center; " +
            "margin: 16px 8px 4px; }" +
            ".sub { text-align: center; color: #666666; " +
            "font-size: 13px; margin: 0 8px 8px; }" +
            "</style></head><body>",
    )
    out.appendLine("<h1>Wordle deck — every card</h1>")
    out.appendLine(
        "<p class=\"sub\">${notes.size} cards, fronts and " +
            "backs exactly as Anki renders them. Refer to a " +
            "card by its number.</p>",
    )
    notes.forEachIndexed { i, note ->
        out.appendLine("<div class=\"card\">")
        out.appendLine(
            "<div class=\"head\">#${i + 1} · ${note.role}</div>",
        )
        out.appendLine("<div class=\"side\">FRONT</div>")
        out.appendLine(note.front)
        out.appendLine("<div class=\"side\">BACK</div>")
        out.appendLine(note.back)
        out.appendLine("</div>")
    }
    out.appendLine("</body></html>")
    return out.toString()
}
