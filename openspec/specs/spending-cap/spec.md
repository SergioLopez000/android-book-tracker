# Spending Cap Specification

## Purpose

Bound the cost of the Firebase Blaze project with a Cloud Billing budget whose Pub/Sub alerts trigger `disableBillingOnBudget`, a function that, once explicitly armed, disables billing on the project when the cost exceeds the budget; because budget data arrives hours late, the overrun is limited to what accrues before the delayed budget alert fires, after which the proxy stops; documented in a runbook (issue #29).

## Requirements

### Requirement: Budget Kill Switch

The project MUST have a Cloud Billing budget whose notifications are published to a Pub/Sub topic, and a function `disableBillingOnBudget` subscribed to that topic that disables billing on the project when the reported cost exceeds the budget amount. The function MUST compare numeric `costAmount` with numeric `budgetAmount` from the message, MUST target only the project it runs in (taken from its runtime environment, never from the message), and MUST call only the Cloud Billing project billing-info endpoint with an empty billing account. A message with cost at or below the budget, or a malformed or non-numeric message, MUST be acknowledged and ignored without changing billing. A project whose billing is already disabled MUST be left as is without error. The function MUST NOT log message payloads beyond the decision and amounts, and MUST NOT hold any secret.

#### Scenario: Budget exceeded disables billing
- GIVEN a budget message with `costAmount` 1.20 and `budgetAmount` 1.00
- WHEN the function runs armed
- THEN it unlinks the billing account from the project

#### Scenario: Under budget does nothing
- GIVEN a budget message with `costAmount` 0.40 and `budgetAmount` 1.00
- WHEN the function runs
- THEN no billing call is made AND the message is acknowledged

#### Scenario: Cost equal to budget does nothing
- GIVEN `costAmount` equal to `budgetAmount`
- WHEN the function runs
- THEN no billing call is made

#### Scenario: Malformed message ignored
- GIVEN a message that is not JSON, lacks the amounts, or carries non-numeric amounts
- WHEN the function runs
- THEN no billing call is made AND the function does not crash or retry forever

#### Scenario: Project is not taken from the message
- GIVEN a message that names another project
- WHEN the function disables billing
- THEN the call targets only the project the function runs in

#### Scenario: Already disabled
- GIVEN the project has billing already disabled
- WHEN an over-budget message arrives
- THEN the function completes without error

#### Scenario: Billing API failure is surfaced
- GIVEN an over-budget message and the Billing API call fails
- WHEN the function runs
- THEN the failure is logged without credentials AND the function reports an error so that the message can be retried

### Requirement: Kill Switch Is Armed Explicitly

The function MUST be unarmed by default: unless the parameter `KILLSWITCH_ARMED` equals `true`, it MUST only log what it would have done and MUST NOT change billing. Arming MUST be a deliberate configuration step documented in the runbook.

#### Scenario: Unarmed logs only
- GIVEN `KILLSWITCH_ARMED` is not `true` and an over-budget message arrives
- WHEN the function runs
- THEN it logs that it would disable billing AND makes no billing call

#### Scenario: Armed acts
- GIVEN `KILLSWITCH_ARMED` is `true` and an over-budget message arrives
- WHEN the function runs
- THEN it disables billing

### Requirement: Spending Cap Runbook

The project runbook (the credentials inventory document and the section it links) MUST document the budget amount and its Pub/Sub topic, the identity the function runs as and the roles it needs (Project Billing Manager on the project and Billing Account Administrator on the billing account), what stops working when billing is disabled (callables, secret reads, the kill switch itself; the app falls back to Open Library and manual entry), that budget data lags so the cap bounds damage but is not instantaneous, and how to re-enable billing (re-link the account, raise the budget or wait for the next month, redeploy, re-set secrets if removed).

#### Scenario: Runbook covers the cap
- GIVEN the runbook
- WHEN it is read
- THEN it states the amount, the topic, the roles, the effects of disabling, the lag caveat and the re-enable steps
