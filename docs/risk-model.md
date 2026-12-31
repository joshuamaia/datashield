# Risk model

> **Educational heuristic, not a certification.** The weights are a reasoned starting point, not the result of a
> statistical study. The index helps to compare situations and to see what reduces exposure.

## Formula

```
index = 100 × Σ (weight × factor)        every factor is between 0 and 1
```

The **original** index treats all data as readable. The **residual** index repeats the calculation after discounting each
occurrence by the effectiveness of its protection. Nothing is random: the same input always gives the same result.

| Factor | Weight | Value |
|---|---|---|
| Category | 25% | worst `category × remaining` |
| Classification | 20% | worst `level × remaining` |
| Quantity | 15% | `log(1 + occurrences) / log(1 + 1,000)`, at most 1, × share still readable |
| Volume | 10% | `log(1 + records) / log(1 + 10,000)`, at most 1, × worst remaining |
| Exposure | 15% | who has access × worst remaining |
| Re-identification | 15% | the larger of the worst direct identifier and the sum of quasi-identifiers ÷ 4 |

`remaining = 1 − effectiveness` of the technique applied.

## Parameters

| Category | | Level | | Who has access | | Technique | Effectiveness |
|---|---|---|---|---|---|---|---|
| Secret, health | 1.00 | Restricted | 1.00 | Public | 1.00 | Suppression | 1.00 |
| Financial | 0.90 | Confidential | 0.70 | Partners | 0.70 | Full mask | 0.97 |
| Identifier | 0.80 | Internal | 0.35 | Organisation | 0.35 | Synthetic | 0.95 |
| Contact | 0.60 | Public | 0.05 | Few authorised people | 0.15 | AES-GCM | 0.90 |
| Location, custom | 0.50 | | | | | Token | 0.85 |
| Demographic | 0.40 | | | | | HMAC pseudonym | 0.75 |
| Network | 0.30 | | | | | Generalisation | 0.65 |
| | | | | | | Partial mask | 0.60 |
| | | | | | | SHA-256 | 0.30 |

A plain hash scores low on purpose. A CPF has few possible values, and the hashing laboratory recovers one from its hash
in under a second.

| Band | Index |
|---|---|
| Low | 0 to 25 |
| Moderate | 26 to 50 |
| High | 51 to 75 |
| Critical | 76 to 100 |

## Example

1,000 records with a restricted CPF each, unprotected, and partners with access:

| Factor | Calculation | Points |
|---|---|---|
| Category | 25 × 0.80 | 20.0 |
| Classification | 20 × 1.00 | 20.0 |
| Quantity | 15 × 1.00 | 15.0 |
| Volume | 10 × 0.75 | 7.5 |
| Exposure | 15 × 0.70 | 10.5 |
| Re-identification | 15 × 1.00 | 15.0 |
| **Index** | | **88, critical** |

## Limits

- It does not know the value of the data to an attacker, the controls around the system or the law that applies.
- Effectiveness is a single number per technique. Real protection depends on keys, context and auxiliary data.
- One readable restricted value keeps the index high even if everything else is protected. This is intended.
- It only sees what the scanner found. A missed occurrence does not count.

The parameters live in `RiskModel`, are versioned with every stored assessment and are shown in the interface.
