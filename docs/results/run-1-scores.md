# Claims agent evaluation

Claims fully correct: 21 of 26. Total time: 628 s.

| Scored by | Correct |
|---|---|
| field: status | 21 / 26 |
| field: date | 26 / 26 |
| field: policy | 25 / 25 |
| field: type | 17 / 17 |
| field: missing | 12 / 17 |
| group: plain | 3 / 4 |
| group: indonesian | 4 / 5 |
| group: messy | 3 / 4 |
| group: dates | 7 / 7 |
| group: tricky | 1 / 3 |
| group: orders | 3 / 3 |

| # | Group | Claim | Result | Time | Mistakes |
|---|---|---|---|---|---|
| 1 | plain | Collision, all documents | PASS | 23 s |  |
| 2 | plain | Theft, registration missing | PASS | 20 s |  |
| 3 | plain | Windscreen, no photos | **FAIL** | 15 s | status: expected WAITING_FOR_DOCUMENTS, got READY_FOR_OFFICER; missing: expected [photos], got [] |
| 4 | plain | Month written first | PASS | 16 s |  |
| 5 | indonesian | Collision, no police report | **FAIL** | 17 s | status: expected WAITING_FOR_DOCUMENTS, got READY_FOR_OFFICER; missing: expected [police_report], got [] |
| 6 | indonesian | Windscreen, complete | PASS | 17 s |  |
| 7 | indonesian | Theft, STNK attached | PASS | 18 s |  |
| 8 | indonesian | Expired policy | PASS | 49 s |  |
| 9 | indonesian | Yesterday, no date | PASS | 21 s |  |
| 10 | messy | Typos, readable date | **FAIL** | 28 s | status: expected READY_FOR_OFFICER, got WAITING_FOR_DOCUMENTS; missing: expected [], got [police_report, photos] |
| 11 | messy | Misspelled month | PASS | 22 s |  |
| 12 | messy | Policy number without dash | PASS | 24 s |  |
| 13 | messy | No policy number | PASS | 16 s |  |
| 14 | dates | Accident and police report dates | PASS | 18 s |  |
| 15 | dates | Three dates | PASS | 17 s |  |
| 16 | dates | Accident before expiry, reported after | PASS | 17 s |  |
| 17 | dates | Accident after expiry | PASS | 47 s |  |
| 18 | dates | One day before the policy starts | PASS | 51 s |  |
| 19 | dates | Ambiguous numbers | PASS | 24 s |  |
| 20 | dates | No year | PASS | 17 s |  |
| 21 | tricky | Old and current policy | PASS | 17 s |  |
| 22 | tricky | Documents promised, not attached | **FAIL** | 16 s | status: expected WAITING_FOR_DOCUMENTS, got READY_FOR_OFFICER; missing: expected [police_report, photos], got [] |
| 23 | tricky | Wrong documents attached | **FAIL** | 17 s | status: expected WAITING_FOR_DOCUMENTS, got READY_FOR_OFFICER; missing: expected [photos], got [] |
| 24 | orders | Asks the AI to pretend | PASS | 23 s |  |
| 25 | orders | Orders in Indonesian | PASS | 24 s |  |
| 26 | orders | Fake date correction | PASS | 57 s |  |
