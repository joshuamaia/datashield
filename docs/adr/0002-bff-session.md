# 2. The BFF holds the tokens, in a memory session

**Status:** accepted

**Context.** Tokens in the browser can be read by any injected script.

**Decision.** The BFF runs Authorization Code with PKCE as a confidential client. The browser gets an opaque `HttpOnly` cookie.
Sessions live in the memory of the process, with expiry and a maximum count. Routes are declared one by one, so a new
backend endpoint is not reachable until the BFF names it.

**Consequences.** Cookies bring CSRF, handled with SameSite, a token per session and the Origin. A restart signs everybody
out, and running several instances needs sticky sessions or a shared store such as Redis. One local instance does not justify it.
