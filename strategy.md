# Hard-Mode Wordle Strategy

Solve in hard mode as fast as possible. An algorithm to
run in your head. (The reasoning behind it lives in
`strategy-why.md`.)

## Guess 1

- Play **RAISE**.

## Guess 2

- Recite the sentences:

> The tangy olden cloth stunk.
> The court pilot's cleats glint and float.
> Adorn it, deter it, lunge!
> The inept had eaten the setup: an ascot can't atone.
> A trope-filled arena irked the attic's early risers.
> The tardy, grimy, spiky taupe indie band.
> Argue the irony and retch, surly Sally.
> An olive at first sight: antsy arson, then serum.
> The state of the obese trait is an asset gone lousy.

- The content words are the 42 guess-2 words. Play
  the one your RAISE pattern calls for.
- Pattern not one of the 42 → go to the Guesses
  3–6 procedure, starting at guess 2.

## Guesses 3–6

For each guess, in order:

- **Step 1 — Seat the floaters.** Anchor the most
  constrained yellow first: seat it in its first
  available position, fit the others around it, pronounce
  the skeleton. No word surfaces → try its next available
  position, and so on.
  - Check: every yellow present; no yellow in a slot
    where it already showed yellow.
- **Step 2 — Pick the phase.** Count the unknown
  letters: the letters of the word not yet seen green
  or yellow. (Known copies are the greens and the
  floaters; the rest of the five are unknown.)
  - 3 or more unknown → Step 3.
  - Exactly 2 unknown → Step 4.
  - 1 or none unknown → completions pictured →
    Step 5.
  - No rule counts or ranks the words that match.
    The steps enumerate; the first word that surfaces
    and matches is the play.

- **Step 3 — Test fresh letters.**
  - A whole window open — slots 1–3 or slots 3–5,
    nothing pinned or seated in it — run the triple
    scan first: the first triple that completes a
    word is the play. (A run of three at slots 2–4
    has no scan; the fill below covers it.)
  - Build the guess from the chant, skipping tested
    letters: **EARO – TILS – NUCY – HDPM – GBF – KWV –
    ZXQJ**.
  - Seat the floaters in the construction.
  - The fill runs over the completions — the words
    that fit the frame — so every Step 3 play is
    itself a possible answer; the fresh letters it
    tests are the ones the fill reaches.
  - Fill the open positions left to right, each
    position in chant order: fresh letters first, and
    where no completion carries a fresh letter,
    tested letters follow in chant order (a
    completion may need a letter already on the
    board). Play the first word the fill completes.
  - At slots 4–5 the fill reads pairs, not letters —
    the closing-pair scan below governs those two
    slots wherever the fill reaches them.

- **Step 4 — Generate the word.**
  - Middle doubles first: E or O pinned at one slot of a
    middle pair (slots 2–3 or 3–4), the other slot open
    → try the double.
  - Otherwise run the scan for the largest adjacent open
    run:
    - Run of 3 → **triple scan**.
    - Run of 2 → **pair scan**.
    - Run of 1 → **one-gap scan**.
  - A scan produces a word → play it.
  - No scan produces a word → chant, slot by slot.

- **Step 5 — Completions pictured.**
  - Play the first completion that surfaces.
  - Exactly two pictured: play one of them. Never spend
    the guess on a probe that cannot itself be the
    answer.

### Triple scan

- Endings (slots 3–5) and openings (slots 1–3): the
  triple inventories live in the code (`Player`'s
  TRIPLES_ENDINGS and TRIPLES_OPENINGS) — the single
  source; this document does not copy them.
- Skip any triple containing a dead letter.
- Middle triples (slots 2–4): search, don't scan.

### Pair scan

- Any adjacent two-open window: slots 1–2, 2–3, 3–4 or
  4–5.
- Heads in chant order; each head's seconds in frequency
  order. The pair inventory — every pair appearing in
  at least five answers — lives in the code
  (`Player`'s PAIR_TABLE), the single source; this
  document does not copy it.
- On the slots 4–5 window the scan is the
  closing-pair scan (next section), not this table.
  Every other window keeps this table.
- Slot each pair into the window, pronounce the whole
  skeleton. First pair that sounds like a word is the
  candidate.
- Skip any pair containing a dead letter.
- One slot of the window already pinned → not a pair
  window; drop to the one-gap scan for that slot.

### Closing-pair scan

- The last two slots are filled by pair, not by
  letter. The inventory is one memorised word list —
  the sentences below; their content words are 33,
  and they carry the 30 most frequent closing pairs
  (slots 4–5 with both letters consonants, the
  Y-final pairs included) and, as a by-product, the
  30 most frequent opening pairs. The pairs in read
  order live in the code (`Player`'s CLOSING_PAIRS),
  the single source; this section states the read.
- Read order: the Y-final pairs first, then the
  doubles, then the digraphs, then the plain
  blends — alphabetical by pair inside each family.
  Skip any pair containing a dead letter.
- Both slots open: read the pairs in order,
  picturing a completion of the frame for each pair;
  the first word that surfaces is the play.
  - At procedure entry — Step 1 done, slot 3
    pinned, slots 4–5 open — this read comes before
    the phase pick.
  - In Step 3, when the fill reaches slots 4–5
    with both open, this read replaces the letter
    fill for those two slots.
  - In Step 4, a pair scan on the 4–5 window is
    this read.
- Slot 4's letter set, slot 5 still open, inside
  the Step 3 fill: try that head's closing seconds
  first, in the read order, before the fill's
  usual letter order. (In Step 4 this state
  cannot arise: slot 5 alone open leaves at most
  one unknown letter, which is Step 5.)
- No pair on the list produces a word → fill
  slots 4–5 by the chant, as before.
- The Y-final family leads the read, so a Y ending
  the list carries is pictured during the read
  itself; the Words-ending-in-Y fallback below
  serves the Y endings the list does not carry.
- The sentences (their content words are the list):

> In a dingy lobby, a shaky bunny with a raspy
> voice madly begged for a tasty pansy; the balmy
> story wasn't ready.
> A gruff chill on the couch: no floss, no brush —
> just slang, depth and one trick.
> The saint turned the crank, on alert for the
> beast; don't drown the board, don't blend the
> clamp — spelt it right by the cairn.
> A scary, toxic, mossy trio.

### One-gap scan

- Slot letters through the gap in chant order — the
  whole chant, skipping only dead letters.
- Pronounce each skeleton. First skeleton that sounds
  like a word is the candidate.
- Never skip a letter for already being on the board:
  the gap may be its double.

### Words ending in Y

- Y cue on sight: slot 5 open, and a vowel pinned at 4,
  or a vowel pinned at 3 with a consonant pinned at 4
  (the _ICY shape) → audition Y at 5. If a Y-ending
  word fits the frame, the scans run over Y-ending
  words only, with slot 5 treated as filled; if none
  fits, play continues uncensored. The cue is
  unconditional — no test of live partners first.
- Otherwise, when the pair scan at slots 4–5 produces
  no word and a Y-ending word fits → audition Y at 5
  and run the pair scan at slots 3–4 over the Y-ending
  words.
- Y pinned at 5 → slot 5 is simply not open; the scans
  run on the remaining slots.

## Standing facts

- Doubles are always in play: a green or yellow letter
  can appear again unless a gray copy caps its count.
- A, I and U never double side by side (AA and UU in no
  answers, II only in RADII). When they double, they
  split.
- E and O are the only vowels that double side by side
  across the middle.
- ST, SH and SS endings: RAISE pins S green at slot 4;
  a guess-2 word carries S there only as that green's
  replay and never tests the ending — probe with an
  S-word instead (STASH, AMASS, BLAST).
- The keyboard shows which letters are alive. It is
  never the scan order.

## The simulator and the prefix sheets

- `./run.sh simulate <answer>` executes this document
  and prints every step. `--all` plays every candidate
  and reports the corpus statistics (a
  loss counts 7 guesses). `--replay` prints the
  simulator's line beside the played line for every
  logged game in `games.csv`.
- Recognition: the **pool** — the candidate set — is
  `answers.txt` plus `extra-candidates.txt`.
  Constructions, seating feasibility, completions and
  the Step 4 scans all recognise the pool. When no
  pool word fits a board, the guess list stands in
  for the pool for that guess and the trace flags
  the escape.
- The extras are the words beyond the fetched list
  that are treated as possible answers: common words
  (a word-frequency bar) that a dictionary attests as
  common words — proper nouns and stem-plus-S forms
  are never candidates — and any answer met in play
  that the fetched list lacks, which is added to the
  file when the game is logged.
- Step 2's gate is the unknown-letter count defined
  there — a count taken from the board itself, never
  from a word list.
- `./run.sh board <screenshot> <guesses> --prefixes`
  prints, for every guess, the state built only from
  the rows above it: greens; floaters with their legal
  slots; exact counts and caps; dead letters; the
  fresh letters that guess tests; and each slot's
  fate — determined (green, or forced: every legal
  seating of the floaters puts the same letter there)
  or open, a slot only a search can fill. Each state
  also prints its dictionary-check fits — the
  guess-list words consistent with the rows above it,
  with their shape census (vowels V, a final Y its
  own class) — so every count an analysis quotes is
  printed under the prefix that produced it. The
  answer is never an input.
- `./run.sh rank <word>:<pattern>…` ranks the legal
  next guesses after a played prefix by expected
  total guesses over the candidates that remain —
  playing a guess costs one guess plus each
  non-winning cell's price, so a word that can
  itself be the answer is credited with its win
  chance in the score. A cell of up to 12 candidates
  is priced exactly (optimal play, memoized, cached
  under `build/` in a file the candidate pool's hash
  names); a larger cell takes the fitted price from
  `fitted-cell-values.tsv`. The information
  (entropy), the expected remainder and the worst
  case print alongside as diagnostics. `--top N`
  sets how many ranked guesses print (default 10),
  and `--played <word>` also reports where the
  played word ranks. At two candidates the
  candidates top the ranking on price alone — Step
  5's rule as a consequence of the prices, not a
  special case. An analysis's best-words list comes
  from this command.
- `./run.sh fit` regenerates
  `fitted-cell-values.tsv`: the strategy simulator's
  games over the whole pool supply the real prefix
  sets, sizes up to 12 are priced exactly, and an
  entropy-greedy Monte Carlo supplies the larger
  sizes' increments, transferred onto the exact
  level at 12 and pooled into a non-decreasing
  curve. Re-run it whenever the candidate pool
  changes; the rank command fails loudly on a size
  the table does not cover.
- `./run.sh shape <word>…` prints a word's shape in
  the same alphabet. A shape quoted in an analysis
  comes from the sheet's census or this command,
  never from a hand derivation: VISTA is CVCCV, and
  hand-classifying it as CVCVC is the error the
  command exists to remove (game #2004, 2026-12-14).
