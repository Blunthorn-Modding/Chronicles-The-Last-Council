# Last Council architecture

This repository builds `last_council`. The common entry point is
`src/main/java/io/github/chronicle/lastcouncil/LastCouncil.java`.

Packages under that directory own the campaign: `council/` and `office/` cover
council/succession rules; `house/` covers Houses and papers; `treaties/`,
`foreign/`, `conflicts/` and `rebellion/` cover political relationships;
`banquet/` and `complications/` cover campaign activities. `server/` connects
those rules to Core, while `network/` contains campaign transport.

`src/client` owns client presentation, `src/main/resources` owns packaged
campaign defaults/assets, and `src/test` owns Java tests. Shared sessions,
authoring, persistence utilities and character cards are consumed from the
versioned Core artifact, not maintained here.

`testing/acoustics` is an optional historical workspace fixture with additional
local runtime prerequisites. It is not required by `gradlew build`.
