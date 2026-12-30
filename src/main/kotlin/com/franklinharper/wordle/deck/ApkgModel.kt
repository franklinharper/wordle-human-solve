package com.franklinharper.wordle.deck

// The model/deck identities are arbitrary but permanent: changing
// them would make Anki treat the package as new on re-import.
const val MODEL_ID = 1473829057L
const val DECK_ID = 2057711934L
const val MODEL_NAME = "Wordle Card"
const val DECK_NAME = "Wordle"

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

internal fun modelJson(timestampSec: Long): JObj = JObj(
    listOf(
        "css" to JStr(MODEL_CSS),
        "did" to JNum(DECK_ID),
        "flds" to modelFieldsJson(),
        "id" to JStr(MODEL_ID.toString()),
        "latexPost" to JStr(LATEX_POST),
        "latexPre" to JStr(LATEX_PRE),
        "latexsvg" to JBool(false),
        "mod" to JNum(timestampSec),
        "name" to JStr(MODEL_NAME),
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

internal fun deckJson(): JObj = JObj(
    listOf(
        "collapsed" to JBool(false),
        "conf" to JNum(1),
        "desc" to JStr(DECK_DESCRIPTION),
        "dyn" to JNum(0),
        "extendNew" to JNum(0),
        "extendRev" to JNum(DECK_EXTEND_REV),
        "id" to JNum(DECK_ID),
        "lrnToday" to JArr(listOf(JNum(DECK_TODAY_INDEX), JNum(2))),
        "mod" to JNum(DECK_MOD_SECONDS),
        "name" to JStr(DECK_NAME),
        "newToday" to JArr(listOf(JNum(DECK_TODAY_INDEX), JNum(2))),
        "revToday" to JArr(listOf(JNum(DECK_TODAY_INDEX), JNum(0))),
        "timeToday" to JArr(listOf(JNum(DECK_TODAY_INDEX), JNum(DECK_TIME_TODAY_SECONDS))),
        "usn" to JNum(-1),
    ),
)
