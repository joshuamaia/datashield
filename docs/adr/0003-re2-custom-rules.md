# 3. RE2 for rules written by users

**Status:** accepted

**Context.** Users write regular expressions that run on the server. The engine of the JDK backtracks and one expression
can hold a CPU for hours.

**Decision.** Custom rules compile with RE2/J, whose time is linear in the input. Expressions that match the empty string are
refused, and there are limits of 200 characters per expression, 50 rules per user and 1,000 matches per value.

**Consequences.** No lookaround and no backreference. The interface says so and explains a refusal.
