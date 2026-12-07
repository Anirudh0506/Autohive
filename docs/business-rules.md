# Business rules (development assumptions)

> **These values are placeholders for development. Tax rates, platform fees and refund policies must be validated by
> business and legal/tax advisers before production use.** They are configuration, not code: change them in
> `backend/src/main/resources/application.yml` or via environment variables, with no rebuild of business logic.

Rules are kept **separately for rentals and resale** because the transactions differ.

## Rental (`autohive.business-rules.rental.*`)

| Setting | Dev value | Notes |
|---|---|---|
| `gst-rate-percent` | 18 | Applied to the rental charge. Whether GST applies to the deposit, and how it applies for individual owners vs registered partners, needs tax advice. |
| `platform-fee-percent` | 10 | Charged on the rental charge. Whether it is shown inclusive or exclusive of tax is undecided. |
| `booking-hold-minutes` | 10 | How long a vehicle is held while the renter completes payment. |
| `cancellation-tiers` | ≥48 h: 100%, ≥24 h: 50%, <24 h: 0% | Hours between cancellation and pickup. Tiers are sorted by the code, so order in config does not matter. |

Refund percentage for a cancellation made `h` hours before pickup is the percentage of the first tier (strictest notice
first) whose `min-hours-before-pickup <= h`. Boundary: exactly 48 h gets 100%, 47 h gets 50%, 24 h gets 50%, 23 h gets 0%.
A partner may later override the tiers per listing (planned, Milestone 4). The security deposit is tracked separately and
is not subject to these tiers.

## Resale (`autohive.business-rules.resale.*`)

Buying and selling in v1 is **enquiry and test-drive only**. The platform does not take the vehicle purchase amount.

| Setting | Dev value | Notes |
|---|---|---|
| `purchase-payments-enabled` | false | Must stay false until a payment and escrow design is approved. |
| `gst-rate-percent` | 0 | Used-vehicle sale tax treatment (including margin schemes) is complex. Not modelled. |
| `platform-fee-percent` | 0 | No commission in v1. |
| `test-drive-min-notice-hours` | 2 | Earliest allowed test-drive slot from now. |
| `listing-expiry-days` | 90 | Active listings expire unless renewed. |

## How the UI gets them

`GET /api/v1/config/business-rules` returns the effective values plus a disclaimer string. The frontend reads this
endpoint instead of hardcoding numbers.
