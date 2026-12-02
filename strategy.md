# Hard-Mode Wordle Strategy: First-Principles Speed Optimization

**Goal:** Solve Wordle in hard mode as fast as possible (minimize wall-clock time).

**Performance:** 3.64 average guesses | 99.5% solve rate | 83% solved in 3-4 guesses

---

## The Core Idea

Wordle is an **information-gathering problem**. You start with ~2,300 possible
answers and need to reach 1. Each guess partitions the remaining candidates by
its feedback pattern (3^5 = 243 possible patterns). The best guess is the one
that creates the most even partition — maximizing expected information gain.

For **wall-clock speed**, we minimize thinking time by:
1. **Memorizing** guess 1 (zero thinking)
2. **Looking up** guess 2 from a small table (near-zero thinking)
3. Using simple **heuristic rules** for guesses 3-6 (fast pattern matching)

---

## Guess 1: RAISE (memorized)

Always open with **RAISE**. No thinking required.

Why RAISE:
- Tests the 5 most informative letters (R, A, I, S, E)
- Highest expected information gain (5.88 bits) among common answer words
- Best worst-case partition (167) of any top opener
- It's an answer word itself (~0.04% instant win)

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
skip to the Guess 3+ heuristic below.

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

## Guesses 3-6: The Narrowing Heuristic

After guesses 1-2, you typically have fewer than 10 candidates left. Use these
principles in order:

### Rule 1: If a word surfaces, play it.

On the clock there is no deliberation step — a good guess
in hand gets played, never held back while you hunt for a
second one to compare it with. The problem in these
guesses is never choosing; it is the stall, when no word
surfaces at all. Everything after this rule is generation
machinery for exactly that moment.

### Rule 2: Generate the guess — seat first, then scan the open run.

Rule 1 covers the word that surfaces. This rule is for the
stall: no word has surfaced, so generate one. First make
the frame as pinned as the board allows (seat the floaters,
take the free cues), then dispatch on the largest adjacent
open run, most specific first: a run of three takes the
triple scan, a run of two the pair scan, a single open slot
the one-gap scan. If no run applies — the open slots are
split, or the frame is still wide open — fall back to the
chant hunt.

**The chant.** The after-RAISE chant — **EARO – TILS –
NUCY – HDPM – GBF – KWV – ZXQJ** — is the one letter order
everything in this rule draws on: every letter, ranked by
how many answers contain it (E 46%, A 39%, R 36%, O and T
29%; the ranking swaps two near-ties against raw slot
frequency: U before C, M before G). The on-screen keyboard
is only a liveness check — which letters are still alive —
never the scan order; keyboard order is geography, not
usefulness. What varies between uses is never the order —
it is the filter: hunts skip tested letters, the one-gap
scan skips only dead ones, and the pair scan skips any pair
containing a dead letter. RAISE's five letters sit at their
frequency places because a scan that cannot name a letter
can never propose it as a double; on a hunt they cost
nothing, since RAISE has always tested them by the time
the chant runs and the hunt's effective order starts at O.

**Before the scans: seat floaters, take free cues.**

*Floating yellows.* When letters are yellow and unplaced,
place them by slots before scanning: anchor the most
constrained yellow first (the one with the fewest legal
slots), fit the others around it, and pronounce each
skeleton — words surface by sound (_ _ A _ _ with O at 2
sounds out LOA—, and LOAMY is there). Don't hunt for a
familiar word that merely contains the yellows; it will
happily park one in a slot the board already ruled out
(ALOHA after FLOAT, in the LOAMY game). Fill any slots
left over from the chant, in order. Before playing, check:
every yellow present, and no yellow sitting in a slot
where it already showed yellow. Seating floaters defines
the frame the scans run on — and a floater with only one
legal slot inside a pair window turns that window into a
one-gap problem.

*Middle doubles.* E and O are the only letters that double
side by side across the middle — slots 2–3 and above all
3–4 (107 answers carry an EE or an OO across those slots).
When E or O is pinned at one slot of a middle pair and the
pair's other slot is open, try the double first, before
any scan: with E pinned at 4, E itself tops slot 3's
candidates, and with O pinned at 4, O tops slot 3's by a
wide margin (STEER was won this way: E green at 4, the
second E at 3). A, I and U never double side by side — AA
and UU appear in no answers at all, II in one (RADII) — so
never spend a slot doubling them adjacently; when they
double, they split (MADAM, CIVIC).

**Three adjacent open: the triple scan.** When three slots
in a row are all consonants — the shape that stalls
generation — run the triple scan for that end of the word.
Endings (slots 3–5): **TCH · NCH · RCH · LCH · GHT · RTH ·
NTH · RST · MPH · RSH** — ten triples covering about
four-fifths of answers that end in three consonants. Most
are the pair scan's pairs with one letter in front: CH
takes T, N, R, L; HT takes G; TH takes R, N. Openings
(slots 1–3): **STR · SCR · THR · SHR · SPR · SPL**. Skip
any triple containing a letter already known dead; if no
triple produces a word, fall back to the chant, slot by
slot. Triples in the middle (slots 2–4) are a long tail —
search them, don't scan them.

**Two adjacent open: the pair scan.** Don't scan letter by
letter — scan pairs. The scan is general: it applies to
any adjacent two-open window (slots 1–2, 2–3, 3–4 or 4–5),
not just endings, and its pairs are all pairs — consonant
pairs, vowel-led pairs, consonant-vowel pairs and doubles
in one inventory, because at some windows the vowel-led
pairs are the largest shape there is (at slots 3–4 they
are 40% of answers; the old consonants-only ending scan
could not generate SAUCE at all). Heads run in chant
order; each head's seconds run in frequency order, pooled
across all adjacent windows. The table lists every pair
that appears in at least five answers:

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
into the window and pronouncing the whole skeleton; the
pair is the unit — K is never tested alone, it rides in
on CK, NK and RK. Skip any pair containing a letter
already known dead. Recognition is the filter: the first
pair that sounds like a word is the candidate. If one
slot of a would-be pair is already pinned, it is not a
pair window at all — the dispatch drops to the one-gap
scan for the remaining slot. If no pair produces a word,
fall back to the chant, slot by slot — with one
exception, at the ending window:

*Words ending in Y.* Y ends 16% of answers. If the pair
scan at slots 4–5 produces no word, test slot 5 directly:
if it has no live consonant partner and no live vowel,
audition Y. (SPICY: C pinned at 4, its partner H barren
and K dead, E and A dead — Y was the only letter left
standing.) Recognition can also call for Y on sight: a
vowel pinned at slot 3 with a consonant pinned at slot 4
puts Y on the slot-5 audition list at once — _ICY (SPICY,
JUICY) is the sharpest case — and a vowel pinned at slot
4 (DECOY, INLAY) does the same. With Y live or pinned at
5, the pair window moves to slots 3–4 and the pair scan
runs there; among pictured completions on an open
Y-frame, a mixed pair tests two letters and can solve
just as well, while a double is played when it is itself
a live candidate (the consonant before Y doubles in 28%
of Y-ending answers — CANNY, TALLY, NUTTY). One carry-over
from the old ending scan: ST, SH and SS endings pin S
green at slot 4 from RAISE itself, and no table word
carries S at slot 4, so those games have no mnemonic
guess 2 — probe with an S-word instead (STASH, AMASS,
BLAST).

Deck drills (unchanged for now; their reorganization is
still an open question): a pair-drill board cues the pair
it trains — both letters yellow, known present, never
green — and its answer ends in a clean pair, never a
three-consonant combo; the declared exceptions stand
(ten legacy pairs keep the older one-letter cue, ST and
SH keep RAISE's green S pin with the partner yellow, and
the SS drill pins S at slot 4 with the second S unproven).
While a drill's answer is the board's only completion
over the candidate pool, the board can admit other words
from the guess list; the drill names them on its back
("— also …"), because from the seat they are possible
solutions too — the guess list is what the game enforces,
and the answer list is a snapshot, not a boundary.

**One open slot: the one-gap scan.** Slot letters through
the gap one at a time and pronounce each skeleton. The
order is the chant — the whole chant, RAISE's letters
included: a gap can hide a double of any letter already
on the board, the opener's vowels among them (the second
A in ALPH_), and the chant is the one order that can
propose them all. Skip only letters the board has killed;
never skip a letter for already being on the board — the
gap may be its double. Recognition is the filter: a
skeleton that sounds like a word is the candidate; one
that doesn't is discarded and the scan moves on. This is
not the chant hunt below: the hunt picks letters to
*test* in a probe, this scan finds the letter that
*completes* a pinned frame — the hunt's filter (skip
tested) could never propose the double, and the scan's
filter (pronounce the skeleton) has nothing to pronounce
until only one slot is open.

**No run: the chant hunt.** Build the guess from the
chant: take the first untested letters that fit the
frame, and prefer a word that smuggles in **two** high
chant letters over one that tests a single letter — e.g.
after RAISE came back with R, I, E yellow, OILER (new:
O, L) over WIRER (new: only W). Seat any floaters as
part of the construction. If every chant letter is
already known or dead, the chant is exhausted — work
from the completions you can picture.

### Rule 3: Beware the one-position trap.

If you know 4 of 5 letters (e.g., _OUND, _IGHT, _ATCH), **you're stuck** — hard
mode forces you to guess one completion at a time. This is unavoidable. When you
recognize this pattern:

- **Count the completions you can picture against the guesses you have
  left.** From the seat there is no candidate list to count — the pictured
  ones are what you have. If more keep surfacing than you have guesses, you
  might not solve it: every pictured word may cost a guess. This is rare
  (happens in ~0.5% of games).
- **Play the completions in the order they surface** — first found, first
  played. The clock is the priority, so there is no ranking step; a tied
  family will occasionally cost the game that way (WOOZY, 2026-11-28), and
  that is the accepted price of speed.

### Rule 4: When several completions are in picture, prefer the one that contrasts most.

You can't weigh a guess against candidates you haven't pictured — there is
no list from the seat. And on the clock, a completion that surfaces alone
gets played — never hold it back to hunt for a better-contrasting one. This
rule binds only when completions surface together: then prefer the one
whose frame differs most from the others, since a guess that seats the
shared letters in different slots separates the pictured families whichever
way it lands. (VENOM after RAISE / OLDEN: EBONY, ENJOY and ENVOY all seat
E at 1, VENOM seats it at 2, and it orders O and N the other way from
PEONY — every pictured family answers it differently.)

Exception at two: when exactly two completions are in picture, guess one of
them. A probe that cannot itself be the answer extracts the same information
as picking one, but it can never end the game — on the clock it is strictly
worse. A discriminator earns its slot only when it is itself one of the
pictured completions (SHOOT, in the SCOOT game) or when more than two are
in picture.

**Buy information with fresh letters.** From the seat you never know how many
candidates remain — you are searching, not counting. A guess that tests two
fresh letters rules on more of the unsearched space than one that spends the
guess doubling a single unconfirmed letter. (After RAISE / PILOT / DINGY:
DICKY tests C and K; DIZZY spends the whole guess on Z, twice.)

**Doubles are always in play.** Nothing on the board rules out a second copy
of a letter unless a gray copy caps its count — a green or yellow letter can
always appear again in another slot. 15% of answers contain a doubled letter,
and 226 double a consonant (NUTTY's TT; SCOOT's and YAHOO's OO). When a frame
feels exhausted, try doubling a letter already on the board before scanning
further afield.

The sharpest case is a word ending in Y: the consonant
before the Y doubles in 28% of Y-ending answers (CANNY,
TALLY, NUTTY), and with Y pinned at 5 that shape is
reached for early — see Words ending in Y, in the
narrowing heuristic above.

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

The ~0.5% failure rate comes from inherent hard-mode traps where many words
differ in exactly one position (_ATCH, _OUND, _IGHT, _OLLY, _ILLY, etc.).
No strategy can eliminate these in hard mode.

---

## Key Principles (the "why" behind the strategy)

1. **The 50% Principle:** A letter gives maximum information when it appears in
   ~50% of remaining candidates. E (45.6%) and A (39.2%) are closest to 50%
   across all answers — that's why they're in RAISE.

2. **Position matters more than presence:** A green result (correct position)
   eliminates far more candidates than a yellow. Testing common letters in their
   most frequent positions amplifies information gain.

3. **Distinct letters beat duplicates:** Each unique letter in a guess is a
   separate binary test (present/absent). Duplicate letters waste a slot.

4. **Information then exploitation:** Early guesses should maximize information
   (test many untested letters). Later guesses should exploit constraints to
   narrow to the answer.

5. **Hard mode's fundamental limit:** Once you lock in 4 greens with multiple
   valid completions, you can only try one per turn. The strategy minimizes how
   often you enter this state, but can't prevent it entirely.
