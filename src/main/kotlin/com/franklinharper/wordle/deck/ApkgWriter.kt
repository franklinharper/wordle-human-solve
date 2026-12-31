package com.franklinharper.wordle.deck

import java.math.BigInteger
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * A minimal .apkg writer replicating genanki's output exactly
 * (verified by the equivalence gate against the Python build):
 * the same SQLite schema and col row, the same note GUIDs, the
 * same models/decks JSON. There is no maintained Java/Kotlin
 * genanki equivalent (checked 2026-11-09); this is the port of
 * the parts of genanki this deck uses.
 */

// genanki's base91 table (Anki's own GUID alphabet).
private const val BASE91_TABLE =
    "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789" +
        "!#\$%&()*+,-./:;<=>?@[]^_`{|}~"

// guid_for folds the first 8 digest bytes into one integer,
// one byte (8 bits, masked to 0xFF) at a time.
private const val GUID_DIGEST_BYTE_COUNT = 8
private const val BITS_PER_BYTE = 8
private const val BYTE_MASK = 0xFFL

/**
 * genanki's guid_for: SHA-256 of the values joined with "__",
 * the first 8 bytes as a big-endian integer, rendered in base91.
 */
fun guidFor(vararg values: String): String {
    val hashStr = values.joinToString("__")
    val digest =
        MessageDigest
            .getInstance("SHA-256")
            .digest(hashStr.toByteArray(Charsets.UTF_8))
    var hashInt = BigInteger.ZERO
    for (i in 0 until GUID_DIGEST_BYTE_COUNT) {
        hashInt =
            hashInt
                .shiftLeft(BITS_PER_BYTE)
                .add(BigInteger.valueOf(digest[i].toLong() and BYTE_MASK))
    }
    val base = BigInteger.valueOf(BASE91_TABLE.length.toLong())
    val reversed = StringBuilder()
    var rest = hashInt
    while (rest > BigInteger.ZERO) {
        val (quotient, remainder) = rest.divideAndRemainder(base)
        reversed.append(BASE91_TABLE[remainder.toInt()])
        rest = quotient
    }
    return reversed.reverse().toString()
}

// genanki's fixed collection schema (apkg_schema.py), verbatim.
private const val APKG_SCHEMA = """
CREATE TABLE col (
    id              integer primary key,
    crt             integer not null,
    mod             integer not null,
    scm             integer not null,
    ver             integer not null,
    dty             integer not null,
    usn             integer not null,
    ls              integer not null,
    conf            text not null,
    models          text not null,
    decks           text not null,
    dconf           text not null,
    tags            text not null
);
CREATE TABLE notes (
    id              integer primary key,
    guid            text not null,
    mid             integer not null,
    mod             integer not null,
    usn             integer not null,
    tags            text not null,
    flds            text not null,
    sfld            integer not null,
    csum            integer not null,
    flags           integer not null,
    data            text not null
);
CREATE TABLE cards (
    id              integer primary key,
    nid             integer not null,
    did             integer not null,
    ord             integer not null,
    mod             integer not null,
    usn             integer not null,
    type            integer not null,
    queue           integer not null,
    due             integer not null,
    ivl             integer not null,
    factor          integer not null,
    reps            integer not null,
    lapses          integer not null,
    left            integer not null,
    odue            integer not null,
    odid            integer not null,
    flags           integer not null,
    data            text not null
);
CREATE TABLE revlog (
    id              integer primary key,
    cid             integer not null,
    usn             integer not null,
    ease            integer not null,
    ivl             integer not null,
    lastIvl         integer not null,
    factor          integer not null,
    time            integer not null,
    type            integer not null
);
CREATE TABLE graves (
    usn             integer not null,
    oid             integer not null,
    type            integer not null
);
CREATE INDEX ix_notes_usn on notes (usn);
CREATE INDEX ix_cards_usn on cards (usn);
CREATE INDEX ix_revlog_usn on revlog (usn);
CREATE INDEX ix_cards_nid on cards (nid);
CREATE INDEX ix_cards_sched on cards (did, queue, due);
CREATE INDEX ix_revlog_cid on revlog (cid);
CREATE INDEX ix_notes_csum on notes (csum);
"""

// genanki's fixed col row (apkg_col.py), verbatim; the models
// and decks columns start as '{}' and the placeholder deck, and
// are replaced by the updates below, exactly as genanki does.
private const val APKG_COL = """
INSERT INTO col VALUES(
    null,
    1411124400,
    1425279151694,
    1425279151690,
    11,
    0,
    0,
    0,
    '{
        "activeDecks": [
            1
        ],
        "addToCur": true,
        "collapseTime": 1200,
        "curDeck": 1,
        "curModel": "1425279151691",
        "dueCounts": true,
        "estTimes": true,
        "newBury": true,
        "newSpread": 0,
        "nextPos": 1,
        "sortBackwards": false,
        "sortType": "noteFld",
        "timeLim": 0
    }',
    '{}',
    '{
        "1": {
            "collapsed": false,
            "conf": 1,
            "desc": "",
            "dyn": 0,
            "extendNew": 10,
            "extendRev": 50,
            "id": 1,
            "lrnToday": [
                0,
                0
            ],
            "mod": 1425279151,
            "name": "Default",
            "newToday": [
                0,
                0
            ],
            "revToday": [
                0,
                0
            ],
            "timeToday": [
                0,
                0
            ],
            "usn": 0
        }
    }',
    '{
        "1": {
            "autoplay": true,
            "id": 1,
            "lapse": {
                "delays": [
                    10
                ],
                "leechAction": 0,
                "leechFails": 8,
                "minInt": 1,
                "mult": 0
            },
            "maxTaken": 60,
            "mod": 0,
            "name": "Default",
            "new": {
                "bury": true,
                "delays": [
                    1,
                    10
                ],
                "initialFactor": 2500,
                "ints": [
                    1,
                    4,
                    7
                ],
                "order": 1,
                "perDay": 20,
                "separate": true
            },
            "replayq": true,
            "rev": {
                "bury": true,
                "ease4": 1.3,
                "fuzz": 0.05,
                "ivlFct": 1,
                "maxIvl": 36500,
                "minSpace": 1,
                "perDay": 100
            },
            "timer": 0,
            "usn": 0
        }
    }',
    '{}'
);
"""

/** One note to write: its role (GUID seed), front and back HTML. */
data class DeckNote(
    val role: String,
    val front: String,
    val back: String,
)

// Parameter positions in the notes INSERT, in the notes
// table's column order (id, guid, mid, mod, usn, tags,
// flds, sfld, csum, flags, data).
private const val NOTE_PARAM_ID = 1
private const val NOTE_PARAM_GUID = 2
private const val NOTE_PARAM_MID = 3
private const val NOTE_PARAM_MOD = 4
private const val NOTE_PARAM_USN = 5
private const val NOTE_PARAM_TAGS = 6
private const val NOTE_PARAM_FLDS = 7
private const val NOTE_PARAM_SFLD = 8
private const val NOTE_PARAM_CSUM = 9
private const val NOTE_PARAM_FLAGS = 10
private const val NOTE_PARAM_DATA = 11

// Parameter positions in the cards INSERT, in the cards
// table's column order (id, nid, did, ord, mod, usn,
// type, queue, due, ivl, factor, reps, lapses, left,
// odue, odid, flags, data).
private const val CARD_PARAM_ID = 1
private const val CARD_PARAM_NID = 2
private const val CARD_PARAM_DID = 3
private const val CARD_PARAM_ORD = 4
private const val CARD_PARAM_MOD = 5
private const val CARD_PARAM_USN = 6
private const val CARD_PARAM_TYPE = 7
private const val CARD_PARAM_QUEUE = 8
private const val CARD_PARAM_DUE = 9
private const val CARD_PARAM_IVL = 10
private const val CARD_PARAM_FACTOR = 11
private const val CARD_PARAM_REPS = 12
private const val CARD_PARAM_LAPSES = 13
private const val CARD_PARAM_LEFT = 14
private const val CARD_PARAM_ODUE = 15
private const val CARD_PARAM_ODID = 16
private const val CARD_PARAM_FLAGS = 17
private const val CARD_PARAM_DATA = 18

/** Write the notes as a genanki-identical .apkg at [outFile]. */
fun writeApkg(
    notes: List<DeckNote>,
    outFile: Path,
    identity: DeckIdentity = WORDLE_IDENTITY,
) {
    val timestampMs = System.currentTimeMillis()
    val timestampSec = timestampMs / 1000

    val dbFile = Files.createTempFile("wordle-deck", ".anki2")
    try {
        DriverManager
            .getConnection("jdbc:sqlite:${dbFile.toAbsolutePath()}")
            .use { conn ->
                createCollectionSchema(conn)
                updateColJson(conn, timestampSec, identity)
                insertNotesAndCards(conn, notes, timestampSec, timestampMs, identity)
            }
        writeApkgZip(dbFile, outFile)
    } finally {
        Files.deleteIfExists(dbFile)
    }
}

private fun createCollectionSchema(conn: Connection) {
    conn.createStatement().use { st ->
        // JDBC executes one statement per call (unlike
        // sqlite3's executescript), so run the schema's
        // statements one by one. The schema is pure DDL
        // with no semicolons inside literals.
        for (part in APKG_SCHEMA.split(";")) {
            if (part.isNotBlank()) st.execute(part)
        }
        st.execute(APKG_COL)
    }
}

private fun updateColJson(
    conn: Connection,
    timestampSec: Long,
    identity: DeckIdentity,
) {
    val decksJson =
        dumpJson(
            JObj(
                listOf(
                    "1" to defaultDeckJson(),
                    identity.deckId.toString() to deckJson(identity),
                ),
            ),
        )
    val modelsJson =
        dumpJson(
            JObj(listOf(identity.modelId.toString() to modelJson(timestampSec, identity))),
        )
    conn
        .prepareStatement("UPDATE col SET decks = ?")
        .use { ps ->
            ps.setString(1, decksJson)
            ps.executeUpdate()
        }
    conn
        .prepareStatement("UPDATE col SET models = ?")
        .use { ps ->
            ps.setString(1, modelsJson)
            ps.executeUpdate()
        }
}

private fun insertNotesAndCards(
    conn: Connection,
    notes: List<DeckNote>,
    timestampSec: Long,
    firstId: Long,
    identity: DeckIdentity,
) {
    var nextId = firstId
    conn
        .prepareStatement(
            "INSERT INTO notes VALUES(?,?,?,?,?,?,?,?,?,?,?)",
        ).use { ps ->
            conn
                .prepareStatement(
                    "INSERT INTO cards VALUES(?,?,?,?,?,?,?,?,?," +
                        "?,?,?,?,?,?,?,?,?)",
                ).use { cardPs ->
                    for (note in notes) {
                        val noteId = nextId++
                        val cardId = nextId++
                        insertNote(ps, note, noteId, timestampSec, identity)
                        insertCard(cardPs, cardId, noteId, timestampSec, identity)
                    }
                }
        }
}

private fun insertNote(
    ps: PreparedStatement,
    note: DeckNote,
    noteId: Long,
    timestampSec: Long,
    identity: DeckIdentity,
) {
    ps.setLong(NOTE_PARAM_ID, noteId)
    ps.setString(NOTE_PARAM_GUID, guidFor("${identity.guidPrefix}:${note.role}"))
    ps.setLong(NOTE_PARAM_MID, identity.modelId)
    ps.setLong(NOTE_PARAM_MOD, timestampSec)
    ps.setLong(NOTE_PARAM_USN, -1)
    ps.setString(NOTE_PARAM_TAGS, "  ")
    ps.setString(NOTE_PARAM_FLDS, note.front + "\u001F" + note.back)
    ps.setString(NOTE_PARAM_SFLD, note.front)
    ps.setLong(NOTE_PARAM_CSUM, 0)
    ps.setLong(NOTE_PARAM_FLAGS, 0)
    ps.setString(NOTE_PARAM_DATA, "")
    ps.executeUpdate()
}

private fun insertCard(
    cardPs: PreparedStatement,
    cardId: Long,
    noteId: Long,
    timestampSec: Long,
    identity: DeckIdentity,
) {
    cardPs.setLong(CARD_PARAM_ID, cardId)
    cardPs.setLong(CARD_PARAM_NID, noteId)
    cardPs.setLong(CARD_PARAM_DID, identity.deckId)
    cardPs.setLong(CARD_PARAM_ORD, 0)
    cardPs.setLong(CARD_PARAM_MOD, timestampSec)
    cardPs.setLong(CARD_PARAM_USN, -1)
    cardPs.setLong(CARD_PARAM_TYPE, 0)
    cardPs.setLong(CARD_PARAM_QUEUE, 0)
    cardPs.setLong(CARD_PARAM_DUE, 0)
    cardPs.setLong(CARD_PARAM_IVL, 0)
    cardPs.setLong(CARD_PARAM_FACTOR, 0)
    cardPs.setLong(CARD_PARAM_REPS, 0)
    cardPs.setLong(CARD_PARAM_LAPSES, 0)
    cardPs.setLong(CARD_PARAM_LEFT, 0)
    cardPs.setLong(CARD_PARAM_ODUE, 0)
    cardPs.setLong(CARD_PARAM_ODID, 0)
    cardPs.setLong(CARD_PARAM_FLAGS, 0)
    cardPs.setString(CARD_PARAM_DATA, "")
    cardPs.executeUpdate()
}

private fun writeApkgZip(
    dbFile: Path,
    outFile: Path,
) {
    ZipOutputStream(Files.newOutputStream(outFile)).use { zip ->
        zip.putNextEntry(ZipEntry("collection.anki2"))
        Files.copy(dbFile, zip)
        zip.closeEntry()
        zip.putNextEntry(ZipEntry("media"))
        zip.write("{}".toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }
}
