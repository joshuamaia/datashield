# 1. Modular monolith with hexagonal modules

**Status:** accepted

**Context.** The platform has twelve functions that share types and transactions, one team and one machine to run on.

**Decision.** One Spring Boot application split into modules. Each has a framework-free `domain`, an `application` layer with
ports and an `infrastructure` layer with adapters. ArchUnit checks the direction of dependencies in the build. Use cases
use Spring's `@Service` and `@Transactional`: wrapping them would add classes without protecting any rule. Lombok is limited
to JPA entities. MapStruct maps where both sides have the same shape, and records build themselves elsewhere.

**Consequences.** One deployment and simple transactions. A module can be extracted through its ports if there is a
reason. All modules scale together.
