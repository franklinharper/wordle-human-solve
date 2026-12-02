# Hard-Mode Wordle Strategy: First-Principles Speed Optimization

**Goal:** Solve Wordle in hard mode as fast as possible (minimize wall-clock time).

**Performance:** 3.64 average guesses | 99.5% solve rate | 83% solved in 3-4 guesses

---

## The Core Idea

Speed comes from not thinking. Guess 1 is memorized, guess 2
comes from a small table, and guesses 3–6 run on four rules.
Those guesses have two phases: while many words are still
possible, test fresh letters and narrow the field; once only
a few words are left but none surfaces, switch to the scans
that generate the word.

---

## Guess 1: RAISE (memorized)

Always open with **RAISE**. No thinking required. It tests
five of the most informative letters (R, A, I, S, E), and it
is an answer word itself (~0.04% instant win).

---

## Guess 2: Lookup Table (12 entries, covers 48% of games)

After RAISE, look at the feedback and use this table:

| RAISE Feedback       | What You See                  | Play     | New Letters Tested |
|----------------------|-------------------------------|----------|--------------------|
| ⬛⬛⬛⬛⬛          | All gray                      | **CLOTH**| C, L, O, T, H     |
| ⬛⬛⬛⬛🟨          | Only E is yellow              | **OLDEN**| O, L, D, N         |
| ⬛⬛🟨⬛⬛          | Only I is yellow              | **PILOT**| P, L, O, T         |
| 🟨⬛⬛⬛⬛          | Only R is yellow              | **COURT**| C, O, U, T         |
| 🟨⬛⬛⬛🟨          | R and E are yellow            | **DETER**| D, T               |
| ⬛🟨⬛⬛⬛          | Only A is yellow (wrong spot) | **FLOAT**| F, L, O, T         |
| ⬛🟩⬛⬛⬛          | A is green (right spot)       | **TANGY**| T, N, G, Y         |
| ⬛⬛⬛🟨⬛          | Only S is yellow              | **STUNK**| T, U, N, K         |
| 🟨🟨⬛⬛⬛          | R and A are yellow            | **ADORN**| D, O, N            |
| ⬛🟨⬛⬛🟨          | A and E are yellow            | **CLEAT**| C, L, T            |
| ⬛⬛⬛⬛🟩          | E is green (right spot)       | **LUNGE**| L, U, N, G         |
| ⬛⬛🟩⬛⬛          | I is green (right spot)       | **GLINT**| G, L, N, T         |

**If your pattern isn't in the table** (52% of games — you got multiple hits):
skip to the Guess 3+ rules below.

### How to memorize this

The twelve words are remembered as sentences — three of
them, whose content words are the table words:

> The tangy olden cloth stunk. The court pilot's cleats
> glint and float. Adorn it, deter it, lunge!

Reciting the sentences brings the words back. The deck
drills the text as a ladder, word by word, plus the whole
text, and drills each pattern-to-word pairing on its own
card.

---

## Guesses 3-6

Two phases. While many words are still possible, the guess's
job is information (Rule 1). Once only a few words are left
but none surfaces — the stall — the job is generation
(Rule 2). Rules 3 and 4 govern the endgame, when completions
are already in picture.

**Seat the floaters first.** In either phase, place the
yellow letters by slots before doing anything else: anchor
the most constrained yellow first (the one with the fewest
legal slots), fit the others around it, and pronounce each
skeleton — words surface by sound (_ _ A _ _ with O at 2
sounds out LOA—, and LOAMY is there). Don't hunt for a
familiar word that merely contains the yellows; it will
happily park one in a slot the board already ruled out
(ALOHA after FLOAT, in the LOAMY game). Before playing,
check: every yellow present, and no yellow sitting in a
slot where it already showed yellow.

**Doubles are always in play.** Nothing on the board rules
out a second copy of a letter unless a gray copy caps its
count — a green or yellow letter can always appear again
in another slot. 15% of answers contain a doubled letter.

### Rule 1: Test fresh letters (many words still possible)

Build the guess around letters the board hasn't tested.
The order is the after-RAISE chant — **EARO – TILS – NUCY
– HDPM – GBF – KWV – ZXQJ** — every letter, ranked by how
many answers contain it (E 46%, A 39%, R 36%, O and T 29%).
Run it from the top and take the first letters that are
still untested and fit the frame, floaters seated. The
on-screen keyboard is only a liveness check, never the
scan order — keyboard order is geography, not usefulness.

Prefer a word that tests **two** fresh letters over one
that tests a single letter: a guess that tests two rules
on more of the unsearched space than one that spends the
guess doubling a single unconfirmed letter. After RAISE /
PILOT / DINGY: DICKY tests C and K; DIZZY spends the whole
guess on Z, twice. And after RAISE came back with R, I, E
yellow: OILER (new: O, L) over WIRER (new: only W).

The chant is the one letter order every procedure in this
strategy draws on — the scans in Rule 2 run on it too.
What varies between uses is never the order; it is the
filter. This rule's filter skips tested letters.

### Rule 2: Generate the word with scans (few words left, none surfaces)

Run the scan sized to the largest adjacent open run, most
specific first. Seat the floaters first (above); a floater
with only one legal slot inside a run shrinks the run.

**Middle doubles — take the free cue first.** When E or O
is pinned at one slot of a middle pair (slots 2–3 or 3–4)
and the pair's other slot is open, try the double before
any scan: E and O are the only letters that double side by
side across the middle (107 answers), and with E pinned at
4, E itself tops slot 3's candidates (STEER was won this
way). A, I and U never double side by side — AA and UU
appear in no answers, II in one (RADII); when they double,
they split (MADAM, CIVIC).

**Three adjacent open: the triple scan.** Endings (slots
3–5): **TCH · NCH · RCH · LCH · GHT · RTH · NTH · RST ·
MPH · RSH** — ten triples covering about four-fifths of
answers that end in three consonants. Openings (slots
1–3): **STR · SCR · THR · SHR · SPR · SPL**. Skip any
triple containing a dead letter; if no triple produces a
word, fall back to the chant, slot by slot. Triples in the
middle (slots 2–4) are a long tail — search them, don't
scan them.

**Two adjacent open: the pair scan.** Scan pairs, not
letters. The scan is general — any adjacent two-open
window (slots 1–2, 2–3, 3–4 or 4–5) — and its pairs are
all pairs in one inventory: consonant pairs, vowel-led
pairs, consonant-vowel pairs and doubles. (At slots 3–4
the vowel-led pairs are the largest shape, 40% of answers;
the old consonants-only ending scan could not generate
SAUCE at all.) Heads run in chant order; each head's
seconds run in frequency order, pooled across all windows.
The table lists every pair that appears in at least five
answers:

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

Work head by head, second by second, slotting each pair
into the window and pronouncing the whole skeleton. Skip
any pair containing a dead letter. Recognition is the
filter: the first pair that sounds like a word is the
candidate. If one slot of a would-be pair is already
pinned, it is not a pair window — drop to the one-gap
scan for the remaining slot. If no pair produces a word,
fall back to the chant, slot by slot — with one exception
at the ending window:

*Words ending in Y.* Y ends 16% of answers. If the pair
scan at slots 4–5 produces no word, test slot 5 directly:
if it has no live consonant partner and no live vowel,
audition Y (SPICY: C pinned at 4, its partner H barren and
K dead, E and A dead — Y was the only letter left
standing). Recognition can also call for Y on sight: a
vowel pinned at slot 3 with a consonant pinned at slot 4
— _ICY (SPICY, JUICY) — and a vowel pinned at slot 4
(DECOY, INLAY) both put Y on the audition list at once.
With Y live or pinned at 5, the pair window moves to
slots 3–4 and the pair scan runs there; among pictured
completions on an open Y-frame, a mixed pair tests two
letters and can solve just as well, while a double is
played when it is itself a live candidate (the consonant
before Y doubles in 28% of Y-ending answers — CANNY,
TALLY, NUTTY). One carry-over: ST, SH and SS endings pin
S green at slot 4 from RAISE itself, and no table word
carries S at slot 4, so those games have no mnemonic
guess 2 — probe with an S-word instead (STASH, AMASS,
BLAST).

*Deck note (unchanged for now; the deck's reorganization
is still an open question):* a pair-drill board cues the
pair it trains — both letters yellow, never green — and
its answer ends in a clean pair, never a three-consonant
combo; the declared exceptions stand (ten legacy pairs,
the S-pinned ST/SH drills, the SS any-ending drill). A
drill names any other guess-list words its board admits
on its back ("— also …"): from the seat they are possible
solutions too.

**One open slot: the one-gap scan.** Slot letters through
the gap one at a time and pronounce each skeleton. The
order is the chant — the whole chant, RAISE's letters
included, skipping only letters the board has killed: a
gap can hide a double of any letter already on the board
(the second A in ALPH_), and the chant is the one order
that can propose them all. This scan *completes* a pinned
frame, where Rule 1 *tests* letters in a probe — the
hunt's filter could never propose the double, and this
scan's filter has nothing to pronounce until only one
slot is open.

### Rule 3: The one-position trap — play completions as they surface

If you know 4 of 5 letters (e.g., _OUND, _IGHT, _ATCH),
**you're stuck** — hard mode forces you to guess one
completion at a time. This is unavoidable. When you
recognize this pattern:

- **Count the completions you can picture against the
  guesses you have left.** From the seat there is no
  candidate list to count — the pictured ones are what you
  have. If more keep surfacing than you have guesses, you
  might not solve it: every pictured word may cost a
  guess. This is rare (happens in ~0.5% of games).
- **Play the completions in the order they surface** —
  first found, first played. The clock is the priority, so
  there is no ranking step; a tied family will occasionally
  cost the game that way (WOOZY, 2026-11-28), and that is
  the accepted price of speed.

### Rule 4: Completions together — prefer the one that contrasts most

You can't weigh a guess against candidates you haven't
pictured — there is no list from the seat. And on the
clock, a completion that surfaces alone gets played —
never hold it back to hunt for a better-contrasting one.
This rule binds only when completions surface together:
then prefer the one whose frame differs most from the
others, since a guess that seats the shared letters in
different slots separates the pictured families whichever
way it lands. (VENOM after RAISE / OLDEN: EBONY, ENJOY and
ENVOY all seat E at 1, VENOM seats it at 2, and it orders
O and N the other way from PEONY — every pictured family
answers it differently.)

Exception at two: when exactly two completions are in
picture, guess one of them. A probe that cannot itself be
the answer extracts the same information as picking one,
but it can never end the game — on the clock it is strictly
worse. A discriminator earns its slot only when it is
itself one of the pictured completions (SHOOT, in the
SCOOT game) or when more than two are in picture.

---

## What to Expect

Based on simulation against all 2,309 Wordle answers:

| Guesses | % of Games |
|---------|-----------|
| 1       | 0.04%     |
| 2       | 5.7%      |
| 3       | 40.5%     |
| 4       | 40.8%     |
| 5       | 10.5%     |
| 6       | 2.5%      |
| Fail    | 0.5%      |

**Average: 3.64 guesses**

The ~0.5% failure rate comes from inherent hard-mode traps
where many words differ in exactly one position (_ATCH,
_OUND, _IGHT, _OLLY, _ILLY, etc.). No strategy can
eliminate these in hard mode.

---

## Why This Works

- **Position beats presence:** a green eliminates far more
  than a yellow, so common letters are tested in their
  most frequent positions.
- **Distinct letters beat duplicates:** each unique letter
  in a guess is a separate test; a duplicate wastes a slot
  unless the board calls for the double.
- **Information, then exploitation:** early guesses buy
  information; late guesses spend it. The two phases of
  guesses 3–6 are that principle at work.
