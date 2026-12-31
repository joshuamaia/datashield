# 5. Append-only audit trail with an HMAC chain

**Status:** accepted

**Context.** An audit table that an administrator can edit in silence proves little.

**Decision.** Triggers refuse update, delete and truncate, and the application account only has insert and select. Every event
stores an HMAC-SHA256 of its content and of the previous hash. An endpoint recalculates the chain.

**Consequences.** Changes become visible, not impossible: whoever controls the database and the key can rebuild it, and
removing the last events leaves a valid shorter chain. Writing events is serialised. Publishing the last hash to an external
place would be the next step.
