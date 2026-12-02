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

- The content words are the twelve guess-2 words. Play
  the one your RAISE pattern calls for.
- Pattern not one of the twelve → go to Guesses 3–6.

## Guesses 3–6

For each guess, in order:

- **Step 1 — Seat the floaters.** Anchor the most
  constrained yellow first: seat it in its first
  available position, fit the others around it, pronounce
  the skeleton. No word surfaces → try its next available
  position, and so on.
  - Check: every yellow present; no yellow in a slot
    where it already showed yellow.
- **Step 2 — Pick the phase.**
  - Many words still possible → Step 3.
  - Few words left, none pictured → Step 4.
  - Completions pictured → Step 5.

- **Step 3 — Test fresh letters.**
  - Build the guess from the chant, skipping tested
    letters: **EARO – TILS – NUCY – HDPM – GBF – KWV –
    ZXQJ**.
  - Seat the floaters in the construction.
  - Prefer a word testing two fresh letters over one
    testing a single letter.
  - Play it.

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
  - One-position trap (4 of 5 letters known): count the
    pictured completions against the guesses left; play
    them in the order they surface.
  - Several pictured together: play the one whose frame
    contrasts most with the others.
  - Exactly two pictured: play one of them. Never spend
    the guess on a probe that cannot itself be the
    answer.

### Triple scan

- Endings (slots 3–5): **TCH · NCH · RCH · LCH · GHT ·
  RTH · NTH · RST · MPH · RSH**
- Openings (slots 1–3): **STR · SCR · THR · SHR · SPR ·
  SPL**
- Skip any triple containing a dead letter.
- Middle triples (slots 2–4): search, don't scan.

### Pair scan

- Any adjacent two-open window: slots 1–2, 2–3, 3–4 or
  4–5.
- Heads in chant order; each head's seconds in frequency
  order. The table lists every pair appearing in at
  least five answers:

```
E: R A L N E T D S C P M V I Y G F W X B K
A: L R N S T C D I M P K V B U G Y W F Z X
R: E A O I U Y T D R N S G K L C M V P B
O: R N U O T W L S D M V A C P I K B Y F G X Z
T: E H A O R Y I T U C W
I: N L C T D S R E G M V O F A P X B Z K
L: E A O Y L I U T D K V S C P M
S: T H E P S C A L I O Y W K N U M
N: E G T K A D O I C Y N U S
U: N S R T M L E I D C G A P B F
C: H A R K O E L U T I Y
Y: E L O I A P M
H: A O E I U Y T R
D: E Y R I O A G D U L
P: E I A O R L U Y T H P S
M: A E O I P U B Y M
G: E R A O U L H I Y N G
B: E L R O A U I Y B
F: L I E R F O T A U Y
K: E Y I N A
W: E I A O H N R L D
V: E I O A Y
Z: E Y Z
X: I E T
Q: U
J: O U E
```

- Slot each pair into the window, pronounce the whole
  skeleton. First pair that sounds like a word is the
  candidate.
- Skip any pair containing a dead letter.
- One slot of the window already pinned → not a pair
  window; drop to the one-gap scan for that slot.

### One-gap scan

- Slot letters through the gap in chant order — the
  whole chant, skipping only dead letters.
- Pronounce each skeleton. First skeleton that sounds
  like a word is the candidate.
- Never skip a letter for already being on the board:
  the gap may be its double.

### Words ending in Y

- Pair scan at slots 4–5 produces no word → test slot 5:
  no live consonant partner and no live vowel → audition
  Y.
- Y cues on sight: vowel pinned at 3 with a consonant
  pinned at 4 (_ICY pattern), or a vowel pinned at 4 →
  audition Y at 5.
- Y live or pinned at 5 → the pair window moves to slots
  3–4; run the pair scan there.
- On an open Y-frame: a mixed pair tests two letters; a
  double is played when it is itself a live candidate.

## Standing facts

- Doubles are always in play: a green or yellow letter
  can appear again unless a gray copy caps its count.
- A, I and U never double side by side (AA and UU in no
  answers, II only in RADII). When they double, they
  split.
- E and O are the only letters that double side by side
  across the middle.
- ST, SH and SS endings: RAISE pins S green at slot 4
  and no guess-2 word carries S there — probe with an
  S-word instead (STASH, AMASS, BLAST).
- The keyboard shows which letters are alive. It is
  never the scan order.
