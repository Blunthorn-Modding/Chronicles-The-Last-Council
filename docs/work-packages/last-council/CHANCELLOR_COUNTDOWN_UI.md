# Chancellor countdown proposal

20 December 2026. [Open the interactive mockup](../../design/last-council-countdown.html).

## Proposed workflow

- Add one Countdown button to the proceedings header beside Close. It displays the remaining time while a timer is running and stays accessible during discussions, ballots, between meetings, and on the Election page. The header also works at compact screen sizes.
- Opening it shows a small popup with an editable label, minutes and seconds, duration presets, and Start countdown. During a ballot, suggest the label “Vote closes”. Elsewhere suggest “Next meeting”. Either can be changed freely.
- Once running, the popup displays the current label and time, with Stop countdown and Set new countdown. Starting a replacement explicitly replaces the existing timer. Closing the popup returns to the current proceedings view.
- All connected players see the public countdown at the top of their screen. The mockup illustrates a label, remaining time and a thin progress bar. At expiry, zero is shown briefly. The Chancellor continues to control meetings and ballot closure manually.
- The active-play clock is the proposed time basis. Technical pauses, downtime and Building Mode should follow Core's timer rules. An optional Event source for expiry remains a separate design decision.

The proposed default is one shared countdown at a time. Review the normal/compact layout, editing, timer replacement, player HUD and the open-ballot expiry state before native UI work.

## Source check

On 20 December, the checked-out Core `main` and its GitHub branch tip both resolved to `54b99e8` (19 December 2026). That revision implements `EventCountdown` and `EventProgressRuntime` for authored Event delays. `PlayRuntime.elapsedTicks(server)` provides the occupied active-play clock. `EventProgressRuntime.manual` arms an Event, and `due` determines when its configured actions can run. That revision had no independent public countdown controller, timer HUD or start/stop command. The owner confirmed on 21 December that the standalone service still needed to be built.

## Native integration

21 December 2026. The owner approved this placement and confirmed that the public countdown service was still to be implemented. Core now owns the timer, uses a vanilla boss bar, and exposes the same screen via a rebindable U key. Council registers the active assigned Chancellor as an additional manager and opens the Core screen from the proceedings header. The dedicated header remains available on the compact layout and the Election page.

`ProceedingsAccess` opens `CouncilBusinessScreen` through the I key or the proceedings command. The screen's existing `CouncilScreen.frame()` includes the Close button and supports normal and compact layouts. The timer button belongs in this header and the popup should follow the existing vanilla widget framework. Its live label can update independently of the motion and election panels.

Core owns the shared countdown state and display using the existing active-play clock. The Council's registered authority predicate checks `CouncilRuntime.isChancellor` on the server for each timer mutation, independently of operator status. The popup uses the authoritative Core state. Existing Event delay configuration and ballot closure remain independent of timer operations.

Verify the approved control with an assigned non-operator Chancellor and a regular House player, on normal and compact screens. Check starting, cancelling, replacing, reopening, pause/resume, reconnect, and expiry while a ballot is open. Use the actual Core service's supported duration limits and lifecycle rules.

The final development build passed all 263 Java tests and a two-client compact-screen rehearsal. The assigned non-operator Chancellor opened the shared popup, set a timer, returned to proceedings, retained the Election panel through another popup, and stopped the countdown. The other player received the same public boss bar. The Core-only rehearsal verified active-play expiry, pause and clean restart. A complete live Council ballot at expiry remains for group review.
