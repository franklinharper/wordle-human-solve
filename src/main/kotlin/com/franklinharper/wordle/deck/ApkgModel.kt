package com.franklinharper.wordle.deck

// The model/deck identities are arbitrary but permanent: changing
// them would make Anki treat the package as new on re-import.
const val MODEL_ID = 1473829057L
const val DECK_ID = 2057711934L
const val MODEL_NAME = "Wordle Card"
const val DECK_NAME = "Wordle"

// The closing-pair deck's own identities, distinct from
// the main deck's so the two packages import side by side.
const val PAIRS_MODEL_ID = 1526773891L
const val PAIRS_DECK_ID = 2081437655L
const val PAIRS_MODEL_NAME = "Wordle Pairs Card"
const val PAIRS_DECK_NAME = "Wordle Pairs"

// The guess-2 table deck's own identities, distinct
// again, so all three packages import side by side.
const val GUESS2_MODEL_ID = 1593048712L
const val GUESS2_DECK_ID = 2119873456L
const val GUESS2_MODEL_NAME = "Wordle Guess 2 Card"
const val GUESS2_DECK_NAME = "Wordle Guess 2"

/**
 * One deck's Anki identity: the model and deck IDs and
 * names written into its package, its description, and
 * the prefix its note GUIDs are seeded from.
 */
data class DeckIdentity(
    val modelId: Long,
    val deckId: Long,
    val modelName: String,
    val deckName: String,
    val description: String,
    val guidPrefix: String,
)

val WORDLE_IDENTITY =
    DeckIdentity(
        modelId = MODEL_ID,
        deckId = DECK_ID,
        modelName = MODEL_NAME,
        deckName = DECK_NAME,
        description = DECK_DESCRIPTION,
        guidPrefix = "wordle",
    )

val PAIRS_IDENTITY =
    DeckIdentity(
        modelId = PAIRS_MODEL_ID,
        deckId = PAIRS_DECK_ID,
        modelName = PAIRS_MODEL_NAME,
        deckName = PAIRS_DECK_NAME,
        description = PAIRS_DECK_DESCRIPTION,
        guidPrefix = "wordle-pairs",
    )

val GUESS2_IDENTITY =
    DeckIdentity(
        modelId = GUESS2_MODEL_ID,
        deckId = GUESS2_DECK_ID,
        modelName = GUESS2_MODEL_NAME,
        deckName = GUESS2_DECK_NAME,
        description = GUESS2_DECK_DESCRIPTION,
        guidPrefix = "wordle-guess2",
    )

// genanki's default field font size in the model JSON.
private const val FIELD_FONT_SIZE = 20L

// genanki's Model defaults (DEFAULT_LATEX_PRE / DEFAULT_LATEX_POST).
private const val LATEX_PRE =
    """\documentclass[12pt]{article}
\special{papersize=3in,5in}
\usepackage[utf8]{inputenc}
\usepackage{amssymb,amsmath}
\pagestyle{empty}
\setlength{\parindent}{0in}
\begin{document}
"""
private const val LATEX_POST = "\\end{document}"

private const val MODEL_CSS =
    ".card { font-family: arial; font-size: 20px; text-align: center; " +
        "color: black; background-color: white; }"

private const val DECK_DESCRIPTION =
    "Memorized parts of Frank's hard-mode Wordle system: the " +
        "guess-2 mnemonic ladder, the after-RAISE chant " +
        "(EARO - TILS - NUCY - HDPM - GBF - KWV - ZXQJ), the guess-2 table, chant drills on " +
        "real boards, the doubled-consonant-before-Y rule, and the " +
        "ending-pair scan over two-consonant, non-Y endings (ladder " +
        "and drills), and placement drills for boards with three " +
        "floating yellows."

private const val PAIRS_DECK_DESCRIPTION =
    "The closing-pair word list of Frank's hard-mode Wordle " +
        "system: 33 words in four sentence groups, carrying the " +
        "30 most frequent closing pairs (slots 4-5) and the 30 " +
        "most frequent opening pairs."

private const val GUESS2_DECK_DESCRIPTION =
    "The extended guess-2 table of Frank's hard-mode Wordle " +
        "system: 42 RAISE patterns in nine sentences — the " +
        "original twelve and the thirty most frequent " +
        "formerly-untabled ones — with a pattern drill per entry."

internal fun modelJson(
    timestampSec: Long,
    identity: DeckIdentity = WORDLE_IDENTITY,
): JObj = JObj(
    listOf(
        "css" to JStr(MODEL_CSS),
        "did" to JNum(identity.deckId),
        "flds" to modelFieldsJson(),
        "id" to JStr(identity.modelId.toString()),
        "latexPost" to JStr(LATEX_POST),
        "latexPre" to JStr(LATEX_PRE),
        "latexsvg" to JBool(false),
        "mod" to JNum(timestampSec),
        "name" to JStr(identity.modelName),
        "req" to modelReqJson(),
        "sortf" to JNum(0),
        "tags" to JArr(emptyList()),
        "tmpls" to modelTemplatesJson(),
        "type" to JNum(0),
        "usn" to JNum(-1),
        "vers" to JArr(emptyList()),
    ),
)

internal fun modelFieldsJson(): JArr = JArr(
    listOf("Front", "Back").mapIndexed { ord, name ->
        JObj(
            listOf(
                "name" to JStr(name),
                "ord" to JNum(ord.toLong()),
                "font" to JStr("Liberation Sans"),
                "media" to JArr(emptyList()),
                "rtl" to JBool(false),
                "size" to JNum(FIELD_FONT_SIZE),
                "sticky" to JBool(false),
            ),
        )
    },
)

internal fun modelReqJson(): JArr = JArr(
    listOf(
        JArr(
            listOf(
                JNum(0),
                JStr("all"),
                JArr(listOf(JNum(0))),
            ),
        ),
    ),
)

internal fun modelTemplatesJson(): JArr = JArr(
    listOf(
        JObj(
            listOf(
                "name" to JStr("Card 1"),
                "qfmt" to JStr("{{Front}}"),
                "afmt" to JStr("{{FrontSide}}<hr id=\"answer\">{{Back}}"),
                "ord" to JNum(0),
                "bafmt" to JStr(""),
                "bqfmt" to JStr(""),
                "bfont" to JStr(""),
                "bsize" to JNum(0),
                "did" to JNull,
            ),
        ),
    ),
)

// genanki's fixed deck-JSON values: its placeholder deck's
// limits and mod stamp, and the created deck's. The *Today
// counters are [day index, count] pairs; genanki stamps
// them with day 163, and timeToday's count is seconds.
private const val DEFAULT_DECK_EXTEND_NEW = 10L
private const val DECK_EXTEND_REV = 50L
private const val DEFAULT_DECK_MOD_SECONDS = 1425279151L
private const val DECK_MOD_SECONDS = 1425278051L
private const val DECK_TODAY_INDEX = 163L
private const val DECK_TIME_TODAY_SECONDS = 23598L

internal fun defaultDeckJson(): JObj = JObj(
    listOf(
        "collapsed" to JBool(false),
        "conf" to JNum(1),
        "desc" to JStr(""),
        "dyn" to JNum(0),
        "extendNew" to JNum(DEFAULT_DECK_EXTEND_NEW),
        "extendRev" to JNum(DECK_EXTEND_REV),
        "id" to JNum(1),
        "lrnToday" to JArr(listOf(JNum(0), JNum(0))),
        "mod" to JNum(DEFAULT_DECK_MOD_SECONDS),
        "name" to JStr("Default"),
        "newToday" to JArr(listOf(JNum(0), JNum(0))),
        "revToday" to JArr(listOf(JNum(0), JNum(0))),
        "timeToday" to JArr(listOf(JNum(0), JNum(0))),
        "usn" to JNum(0),
    ),
)

internal fun deckJson(identity: DeckIdentity = WORDLE_IDENTITY): JObj = JObj(
    listOf(
        "collapsed" to JBool(false),
        "conf" to JNum(1),
        "desc" to JStr(identity.description),
        "dyn" to JNum(0),
        "extendNew" to JNum(0),
        "extendRev" to JNum(DECK_EXTEND_REV),
        "id" to JNum(identity.deckId),
        "lrnToday" to JArr(listOf(JNum(DECK_TODAY_INDEX), JNum(2))),
        "mod" to JNum(DECK_MOD_SECONDS),
        "name" to JStr(identity.deckName),
        "newToday" to JArr(listOf(JNum(DECK_TODAY_INDEX), JNum(2))),
        "revToday" to JArr(listOf(JNum(DECK_TODAY_INDEX), JNum(0))),
        "timeToday" to JArr(listOf(JNum(DECK_TODAY_INDEX), JNum(DECK_TIME_TODAY_SECONDS))),
        "usn" to JNum(-1),
    ),
)
