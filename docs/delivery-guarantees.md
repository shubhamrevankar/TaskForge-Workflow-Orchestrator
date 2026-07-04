# Delivery and idempotency guarantee matrix

| Boundary | Guarantee | Mechanism / required cooperation |
|---|---|---|
| API trigger | one durable run per project/workflow/key | PostgreSQL unique constraint; concurrent conflict reread |
| node activation | one active/succeeded node state per run/definition | partial unique index and conditional insert |
| state transition | one accepted transition per current lease/token | conditional database update and transaction |
| schedule occurrence | one run per schedule/occurrence | deterministic trigger key plus due-row locking |
| outbox publication | at least once | commit with state, retry until published; duplicate publish allowed |
| Redis delivery | at least once | consumer groups, pending claim, ACK after durable handling |
| HTTP side effect | at least once unless target cooperates | stable `Idempotency-Key` and `X-TaskForge-Operation-Key` equal to step-run UUID |
| inbound callback | one inbox record per project/source/message ID | durable inbox unique constraint; duplicate response is explicit |
| ambiguous timeout | not declared successful | external operation state remains `AMBIGUOUS` until callback/query/operator evidence |

There is no universal exactly-once external execution claim. A remote service may commit while its response is lost. Cooperative targets persist the stable operation key and return the prior result on repetition. Callback sources use their own stable message ID; reordering is accepted, duplicates are identified, and dedup retention must exceed the producer's retry horizon. Operators must resolve ambiguity from evidence rather than forcing success blindly.

Fault-injection coverage targets every side of trigger commit, outbox publish/mark, Redis receive/ACK, lease acquisition/expiry, HTTP request/response, completion commit, callback insert, and schedule claim. Database invariants are exact at their constraint boundary; network delivery remains at least once.
