# Last Council pre-session choices

[Open the interactive mockup](../../design/last-council-pre-session.html)

## Player flow

1. The Chancellor assigns a House to each player using Players → House & papers. Players join participation as they do now.
2. The representative opens **My house → Prepare papers**. They choose one private House secret, one general secret and the configured number of distinct House goals. The stock setup requires two goals.
3. In the same screen they select **Volunteer for the Crown** or **Prefer not to run**, then save. They can come back to change their choices before the slate is set. Both preferences may result in candidacy if the available slots need filling.
4. The Chancellor sets the slate from **Players → House & papers**. The aggregate readiness list shows House, representative and readiness, with a volunteer count. It hides the individual preferences, specific picks and eventual knowledge links.
5. The game announces the candidate slate after it is saved. Players whose goals depend on the result repair those choices before first play. Starting session one issues the chosen papers, resolves any number variables, applies eligible optional needs and draws the existing shared knowledge. Later sessions use those same papers.

### Player choices for review

- Show the representative the five stock alternatives for their own House and a stable private shortlist of three eligible general secrets. The stock pool fits separate shortlists for all 16 Houses. A smaller or more tightly scoped custom pool can produce a shorter shortlist. Saved picks stay private and require a compatible option for each House before play can start.
- Each secret has an author-controlled positive setting. A House can choose one positive and one negative secret, or two negative secrets. All eligible goals are available and can repeat across Houses. Facts shown before the draw use their authored text and number ranges. Resolve numbers and references only when issuing the papers. Reuse those exact resolved values for every recipient.
- Crown-dependent goals can be chosen provisionally. Flag only the goals that became unavailable after the draw and reopen just those slots. Hold first play until affected players save replacements. Use the fixed slate to validate goals that require another candidate. For passive eligibility outside goals, retain the current distinction between being a candidate and having a Council vote.

### Slate sizes

| Online participating Houses | Crown candidates |
| --- | ---: |
| 0–5 | Setup remains open |
| 6–11 | 3 |
| 12–15 | 4 |
| 16 or more | 5 |

The Chancellor is separate from the House count and must be assigned and present to set the slate. When volunteers match the slots, seat them all. When too many volunteer, draw from them uniformly. When too few volunteer, seat them all and draw the remaining names from the other eligible Houses. Every assigned House must check in. Confirm the snapshot with the Chancellor before committing. A saved slate survives restart. A pre-start cast change invalidates the slate and requires explicit confirmation before setting a new one. Going offline temporarily can delay start, and reconnecting restores the same slate.

## Implementation slices

1. **Private drafts and eligibility.** Extend the Council content authority and editor's existing IDs. Add a Council-owned, world-local preparation store keyed by representative UUID and assigned House. Pin catalogue and roster revisions. Validate applicable Houses, goal counts, unique reservations, incompatible secrets and active-house references at the server. Keep IDs, private text and exact preference on the owner's authenticated responses only. Provide bounded response pages. Clear or revalidate a player's draft after reassignment or catalogue edits. Reject stale or conflicting saves without changing another person's draft.
2. **Candidate selection and readiness.** Create a pure, seedable slate selection function for the three cast bands and all volunteer cases. Save the exact checked-in roster, candidate result and compatible draft revisions using one atomic preparation write before broadcasting. Use a short confirmation in **House & papers** and the existing public House projection for candidacy. Check the fixed slate when opening the first Regency ballot. Preserve the existing rules for later Regency rounds, including attendance and voluntary withdrawal.
3. **First-session issuance.** Add a shared Core session-start preflight entry point for the command and menu if the current start handlers need it. Keep readiness rules in Last Council. Preflight can explain a missing Chancellor, Houses or paper choices before activating play. Pin the exact ready selections and use the Council issuer's pending receipt to save the complete result before sharing it. Reuse existing goal and secret rendering, optional needs, capped sharing and paper requests. Recovery replays the saved result and keeps private data private.
4. **Replay and compatibility.** Already-issued worlds keep their cast and election history. A fresh run archives and clears its preparation alongside the other Council runtime ledgers. Reusable scenario exports contain the catalogue and its draw settings. Legacy stored selections and author-managed templates keep their stable IDs. Include restart, replay, stale-client, concurrent reservation and partial-issuance tests.
5. **Native acceptance.** Test an exact, oversubscribed and undersubscribed slate, the 6/12/16 boundaries, an offline or missing representative, resolving a goal invalidated by the slate, and an unready or stale start attempt through both existing Core entry points. Run two independent player views alongside the Chancellor to verify that choices, preferences and knowledge links stay private. Confirm activation, reconnect and replay without rerolls.

## Regency results during play

An outright majority still elects the candidate. With more than two remaining candidates and a unique last-place finish, only that candidate is eliminated. A tie for last keeps the entire slate for a later meeting. The final round can end with the throne vacant. The public result says whether the election continues and preserves the existing Council voting rights of eliminated Houses.
