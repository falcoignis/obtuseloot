# Ecosystem Dashboard Guide

`/ol debug dashboard` counts the items players have equipped at that moment. An offline simulation writes the same page
from its own items. "No data" means that the report counted nothing for that value. "Not measured" means that only a
finished offline simulation measures it, so a server never shows a number there.

## Summary tiles
- **Dominance Index**: the share of the most common ability family. 1.0 means that every ability is in one family.
- **Branch Entropy**: how evenly the abilities are spread over their branches. Higher is more varied.
- **Trait Variance**: how unequal the trigger and mechanic counts are. It also grows with the number of items.
- **Lineage Concentration**: the chance that two items picked at random share a lineage. 1.0 means that all of them do.
- **END, TNT, NSER, PNNC, Diagnostic Status Light, Ecosystem Status**: offline simulation only.

## Panels
- **Ability Families, Most Common First**: whether a few families dominate or many stay active.
- **Trait Interaction Heatmap**: trait-pair co-occurrence; bright cells indicate strong pair lock-in.
- **Ability Triggers and Mechanics**: how many abilities use each trigger and each mechanic.
- **Items per Lineage**: whether lineages remain diverse or a few of them hold most items.
- **Species & Niche Health, Co-Evolution Context, Ecosystem Health Gauge, Ecology Diagnostic**: offline simulation only.

## Healthy ecosystem signs
- Dominance Index remains moderate.
- Branch Entropy stays high.
- Heatmap shows many active pairings. The diagonal is each trait with itself, so it is always bright.

## Collapse warning signs
- Dominance Index spikes while Branch Entropy drops.
- One or two lineages take most of the items.
- Heatmap shows extreme concentration (few pairings overwhelmingly bright).

## Heatmap interpretation
- Very bright `precisionAffinity × resonance` can indicate hidden precision-resonance generation bias.
- Very dim or absent `mobilityAffinity × resonance` can indicate missing interaction support.
- Heavy `chaosAffinity × volatility` concentration can indicate future collapse pressure.

## Comparing reports
Compare reports from the same server over time; there is no fixed limit that means trouble. The abilities that work on a
server belong to three families, and even a varied population has a Dominance Index near 0.55 and a Branch Entropy near
2.4. A handful of items always looks concentrated.
