# 6. Background jobs without a broker, progress over SSE

**Status:** accepted

**Context.** Files must not hold a request, and users want to see real progress.

**Decision.** A bounded pool in the application runs the jobs, with a queue limit and a limit per user. Progress is published to
the owner over server-sent events, which are one-way, use plain HTTP and reconnect alone. The interface falls back to polling.

**Consequences.** Nothing else to operate. Work is not distributed and does not survive a restart. Originals are not kept, so
the user sends the file again.
