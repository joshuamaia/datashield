# 4. Files only pass through temporary storage

**Status:** accepted

**Context.** Keeping what users upload would create the exposure the product is meant to reduce.

**Decision.** The original is deleted when processing ends, whatever the result. The protected file stays for 30 minutes or
until the user deletes it. In Docker the directory is a `tmpfs` with fixed names under random identifiers. The database only
receives metadata.

**Consequences.** A restart loses unfinished jobs and results, which are marked as failed or no longer available. Files are
limited to 10 MB by default. Secure erasure is not promised, see [privacy](../privacy.md).
