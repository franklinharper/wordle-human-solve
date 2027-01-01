# Why the Strategy Works

The companion to `strategy.md`. The strategy itself is an
algorithm — steps only. This document holds the reasoning,
the data and the worked examples behind it.

## The core idea

Wordle is an information-gathering problem. You start with
~2,300 possible answers and need to reach 1. Each guess
partitions the remaining candidates by its feedback pattern
(3^5 = 243 possible patterns); the best guess makes the most
even partition, maximizing expected information gain.

Wall-clock speed comes from minimizing thinking time:
memorize guess 1, look up guess 2, and run rules for
guesses 3–6. Simulated against all 2,309 answers:

| Guesses | % of Games |
|---------|-----------|
| 1       | 0.04%     |
| 2       | 5.7%      |
| 3       | 40.5%     |
| 4       | 40.8%     |
| 5       | 10.5%     |
| 6       | 2.5%      |
| Fail    | 0.5%      |

Average: 3.64 guesses, 99.5% solve rate. The ~0.5% failure
rate is inherent to hard mode: families differing in exactly
one position (_ATCH, _OUND, _IGHT, _OLLY, _ILLY) can only be
tried one completion per turn, and no strategy eliminates
that.

## A search without the dictionary

Every procedure in the strategy is a search that runs
without knowing the dictionary. The player does not carry
the word list; what he carries is enumeration orders and a
recognition filter. So every step enumerates
deterministically — slots in position order, letters in
chant order, pairs head by head, seconds in frequency
order — slots each candidate into the frame, pronounces
the skeleton, and lets recognition decide. Nothing in the
algorithm requires knowing which words exist; it only
requires generating candidates in a fixed order and
recognizing the ones that are words. This is why the
seating order for a floating letter is positional — first
available position, then the next: position order is the
enumeration the seat actually has.

## Scan before fill

A scan is a lookup against a closed, memorised inventory
— ten endings, six openings, the pair table — pure
recognition. A fill is a search: slot by slot down the
chant, with dead ends and backtracking. Recognition is
faster than construction in a way practice does not
close, so wherever a closed inventory covers the board's
shape, the strategy scans; the fill is the fallback
engine for the shapes no inventory covers, and its chant
order is the information-buying order — fresh letters
first. Step 4's cascade is built in that order: middle
doubles, triple scan, pair scan, one-gap scan, and only
then the chant tail. Since 2026-12-03 Step 3 follows it
too — a whole open window, slots 1–3 or 3–5, scans
before the fill runs. The change came out of game #1993
(RADAR): minutes of filling over a frame where the
endings scan, had it been recognised, produces RANCH in
seconds.

## Guess 1: RAISE

RAISE tests the five most informative letters, has the
highest expected information gain (5.88 bits) among common
answer words and the best worst-case partition (167). A
letter gives maximum information when it appears in ~50% of
remaining candidates; E (45.6%) and A (39.2%) are closest to
50% across all answers, which is why they anchor the opener.

## Guess 2: sentences, not structure

The table words are remembered as sentences whose
content words are the words themselves. That is the
memorization method — reciting the sentences brings the
words back. An earlier version of the strategy described a
structural taxonomy instead (no hits → CLOTH, one yellow →
…, two yellows → …); it was removed because it describes a
way of deriving the words that is not how they are actually
recalled.

The table grew from twelve patterns to 42 on 2026-12-31:
the thirty most frequent untabled patterns joined, each
with the word the procedure itself plays for that
pattern, carried by six more sentences. The extension
was measured against pair-search memorisation for
guess 2 and won on cost: one board→word association per
pattern, recognition rather than generation, and the
words are the vowel-finding words the untabled search
was producing anyway — the table pre-computes that
search. Twelve patterns covered 48% of games; 42 cover
83%. It changes speed, never the line: every added word
is the procedure's own guess for its pattern.

## The chant

The chant ranks every letter by how many answers contain
it: E, A, R, O, T, I, L, S, N, U, C, Y, H, D, P, M, G, B, F,
K, W, V, Z, X, Q, J (two near-ties are swapped against raw
slot frequency: U before C, M before G). One order serves
every procedure; what varies is the filter — hunts skip
tested letters, the one-gap scan skips only dead ones, the
pair scan skips pairs containing a dead letter.

RAISE's five letters sit at their frequency places because
a scan that cannot name a letter can never propose it as a
double. On a hunt they cost nothing: RAISE has always tested
them by the time the chant runs, so the hunt skips them and
its effective order starts at O.

The one place this is genuinely debatable is the one-gap
scan, where a RAISE letter can only ever be a *second* copy.
Presence frequency overstates its claim on the gap:

| Letter | Presence | ≥2 copies |
|--------|----------|-----------|
| E      | 46%      | 7.5%      |
| A      | 39%      | 3.0%      |
| R      | 36%      | 2.6%      |
| I      | 28%      | 1.0%      |
| S      | 27%      | 2.2%      |

E is still the biggest double in the game (176 answers have
two or more), but 7.5% is not 46%. A demoted order — on-board
letters ranked by double frequency — was considered, as was
a simpler two-pass form (fresh letters in chant order, then
on-board letters in chant order). Neither has been adopted;
the single order stands, for simplicity.

## Phase one: buy information with fresh letters

While many words are possible, a guess is a set of tests:
each unique letter is a separate binary test, and a
duplicate wastes a slot. Testing two fresh letters rules on
more of the unsearched space than doubling a single
unconfirmed letter. After RAISE / PILOT / DINGY, DICKY tests
C and K; DIZZY spends the whole guess on Z, twice. After
RAISE came back with R, I, E yellow, OILER (new: O, L) beats
WIRER (new: only W). Position matters too: a green result
eliminates far more candidates than a yellow, so common
letters are tested in their most frequent positions.

## Floating yellows: seat by slots, not by familiarity

A familiar word will happily park a yellow in a slot the
board already ruled out — ALOHA after FLOAT, in the LOAMY
game. Placing the yellows by slots (most constrained first)
and pronouncing each skeleton surfaces words by sound
instead: _ _ A _ _ with O at 2 sounds out LOA—, and LOAMY
is there.

## Middle doubles

E and O are the only vowels that double side by side, and
they do it across the middle — slots 2–3 and above all 3–4
(107 answers). With E pinned at one slot of the pair, E
itself is the likeliest single letter for the twin slot;
with O pinned at 4, O tops slot 3's candidates by a wide
margin (STEER was won this way: E green at 4, the second E
at 3). A, I and U never double side by side — AA and UU
appear in no answers at all, II in one (RADII) — so when
they double, they split (MADAM, CIVIC).

## Triple scans

Three consonants in a row is the shape that stalls
generation, so the triples are listed rather than derived.
The ten ending triples cover about four-fifths of answers
that end in three consonants. Most are the pair scan's
pairs with one letter in front: CH takes T, N, R, L; HT
takes G; TH takes R, N. Middle triples (slots 2–4) are a
long tail — no list covers them economically.

## The pair scan: why one unified scan

The old scan covered only consonant pairs, and only at the
ending. Measured across the answer list, pair shapes by
window:

| Window    | CC  | VC  | CV  | VV  |
|-----------|-----|-----|-----|-----|
| Slots 4–5 | 41% | 35% | 21% | 2%  |
| Slots 3–4 | 23% | 40% | 27% | 10% |
| Slots 2–3 | 9%  | 41% | 39% | 11% |
| Slots 1–2 | 35% | 13% | 51% | 1%  |

At slots 3–4 the consonant pairs are the *smallest* listed
shape, and the old ending-mined list covered barely a third
of even those. The failure that forced the redesign was
SAUCE (2026-12-01, #1991): the completing pair at slots 3–4
is UC, vowel-led, and no consonant-pair scan can generate
it at all. Hence one scan for every adjacent window, with
all pair shapes in a single inventory.

Heads run in chant order because no frequency order for
heads is right at every window (E is the heaviest head at
endings and middles, cluster heads rule openings), while the
chant is window-neutral and already drilled. Seconds run in
frequency order, pooled across all windows, because the
second letter is the discrimination step — that is where
frequency pays. The table's floor (pairs appearing in at
least five answers, 286 pairs) covers 97% of answers at the
worst window.

## Words ending in Y

Y ends 16% of answers, and no consonant-pair scan could
generate it. The pair before the Y comes in three shapes:
consonant doubles (_ _ CCY — CANNY, TALLY, NUTTY) are 28%
of Y-endings, mixed consonant pairs 37%, and vowel-carrying
pairs 35% — at slot 3 (SPICY, JUICY, GOOFY) or slot 4
(DECOY, INLAY). The vowel shapes pay on recognition, cued
by configuration: a vowel pinned at 3 with a consonant
pinned at 4 puts Y on the audition list at once (_ICY is
the sharpest case), and a vowel pinned at 4 does the same.

Discovery is by elimination, after the pair scan fails:
SPICY was found when C was pinned at 4, its partner H was
barren and K dead, and E and A were dead — Y was the only
letter left standing at slot 5. On an open Y-frame a mixed
pair is the default play (it tests two letters and can
solve just as well); the double is played when it is itself
a live candidate. The limiting case is the old HAPPY board
(RAISE / TANGY / BAWDY): every completion over the answer
list is a double (HAPPY, JAZZY, MAMMY), yet the best play
is CAMPY, a mixed pair that can itself be the answer and
whose feedback names every double.

## The one-gap scan: completing, not testing

The chant hunt and the one-gap scan walk the same order
doing different jobs. The hunt picks letters to *test* in a
probe; the scan finds the letter that *completes* a pinned
frame. Each fails at the other's job: run the scan with the
hunt's filter (skip tested letters) and it can never propose
a double — the second A in ALPH_ becomes unreachable; run
the hunt with the scan's filter (pronounce the skeleton) and
with two or more holes there is no skeleton to pronounce.
That is why the scan keeps the whole chant, RAISE's letters
included, and skips only dead letters.

## The endgame

**The one-position trap.** With 4 of 5 letters known, hard
mode forces one completion per guess, so the only questions
are how many completions you can picture and whether they
fit in the guesses left (~0.5% of games have more pictured
completions than guesses). Playing them in the order they
surface — no ranking step — occasionally costs the game
(WOOZY, 2026-11-28). That is the accepted price of speed:
the alternative is deliberation on every endgame.

**Contrast.** When completions surface together, the one
whose frame differs most separates the pictured families
whichever way it lands. VENOM after RAISE / OLDEN: EBONY,
ENJOY and ENVOY all seat E at 1; VENOM seats it at 2 and
orders O and N the other way from PEONY, so every pictured
family answers it differently. With exactly two pictured,
a probe extracts the same information as picking one but
can never end the game, so it is strictly worse on the
clock — unless the probe is itself a pictured completion
(SHOOT, in the SCOOT game) or more than two are in picture.

## Doubles

15% of answers contain a doubled letter, and 226 double a
consonant (NUTTY's TT; SCOOT's and YAHOO's OO). Nothing on
the board rules out a second copy unless a gray copy caps
the count — which is why every scan in the strategy can
name letters already on the board.

## Closing pairs

**Survey the small set.** When a frame pins the middle
and leaves slots 4–5 open, the freedom that remains is
a pair — and the pair inventory is short: 30 pairs
cover 83% of the candidates that close with two
consonants. The letter-by-letter fill spends its choices
in slot order, reaching the most constrained part of
the word last and one letter at a time. Reading the
pairs first shows the whole space before a letter is
spent (game #2021, 2026-12-31: SPILL spent slot 5 on a
second L, where the pair read — LL, NG, FF, … — would
have laid out the frame's endings first).

**One list, both ends.** The memorised form is a word
list, not a pair list: each word carries an opening
pair as well as a closing one, and the words were
chosen so the 33 of them cover the 30 most frequent
opening pairs too. The pairs are grouped in families —
Y endings, doubles, digraphs, blends — alphabetical
inside each family, so the order is regenerated rather
than recalled, and each family rides on one sentence.
