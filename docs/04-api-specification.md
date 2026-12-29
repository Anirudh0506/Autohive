# AutoHive: API Specification (v1)

Base path `/api/v1`. JSON. Auth: `Authorization: Bearer <access>`. Pagination: `?page=0&size=20&sort=field,dir`; response `meta: {page,size,totalElements,totalPages}`. OpenAPI served at `/swagger-ui.html` (disabled in prod unless enabled by env).
Legend: 🔓 public, 🔑 authenticated, role in brackets.

Error codes: `VALIDATION_FAILED 400`, `UNAUTHENTICATED 401`, `FORBIDDEN 403`, `NOT_FOUND 404`, `CONFLICT 409`, `VEHICLE_UNAVAILABLE 409`, `HOLD_EXPIRED 410`, `INVALID_STATE 409`, `RATE_LIMITED 429`, `PAYMENT_VERIFICATION_FAILED 422`.

## Config
| GET | /config/business-rules 🔓 | effective rental/resale assumptions plus legal-validation disclaimer |

## Auth
| Method | Path | Notes |
|---|---|---|
| POST | /auth/register 🔓 | email, phone, password, fullName |
| POST | /auth/login 🔓 | email/phone + password → access token, sets refresh cookie |
| POST | /auth/otp/login/request 🔓 | phone. Always 202. Sends an OTP only if the number belongs to an active user with a verified phone |
| POST | /auth/otp/login/verify 🔓 | phone, otp → tokens |
| POST | /auth/phone/otp/request 🔑 | sends an OTP to the caller's own number |
| POST | /auth/phone/otp/verify 🔑 | otp → marks phone verified |
| POST | /auth/refresh 🔓 | cookie → new access, rotated refresh |
| POST | /auth/logout 🔓 | revokes the refresh-token family from the cookie. Public so it works with an expired access token |
| POST | /auth/verify-email 🔓 | `{token}`. POST (not GET) so email link scanners cannot consume the single-use token |
| POST | /auth/resend-verification 🔑 | |
| POST | /auth/forgot-password 🔓 | always 202 (no user enumeration) |
| POST | /auth/reset-password 🔓 | token, newPassword |

## Users
| GET/PATCH | /users/me 🔑 | profile |
| POST | /users/me/photo/upload-url 🔑 | presigned PUT |
| POST | /users/me/roles/seller 🔑 | immediate |
| POST | /users/me/roles/dealer, /rental-partner 🔑 | `{businessName, gstin?}` → PENDING until an admin approves |
| POST | /users/me/password 🔑 | change password, ends all sessions |
| POST | /users/me/photo/confirm 🔑 | `{key}`: validates type, size and image signature, then attaches |
| POST | /users/me/deactivate 🔑 | password confirm; blocked by active bookings/holds |

## Catalogue
| GET | /catalogue/brands 🔓, /catalogue/brands/{id}/models, /catalogue/models/{id}/variants | cached |
| GET | /catalogue/cities 🔓 | |

## Buy
| GET | /listings 🔓 | `q, brand, model, minPrice, maxPrice, minYear, maxYear, maxKm, fuel[], transmission[], bodyType[], owners, city, sort(relevance|price_asc|price_desc|newest)` |
| GET | /listings/{id} 🔓 | detail + trust profile + seller summary; increments views |
| GET | /listings/{id}/similar 🔓 | |
| POST | /listings/{id}/enquiries 🔑 | message or callback request |
| POST | /listings/{id}/test-drives 🔑 | preferredAt |
| PUT/DELETE | /favourites/{listingId} 🔑 ; GET /favourites 🔑 | |
| GET | /listings/compare?ids=a,b,c 🔓 | max 3, else 400 |
| POST | /listings/{id}/report 🔑 | |
| GET | /me/recently-viewed 🔑 | |

## Sell [SELLER, DEALER]
| POST | /seller/listings | create draft (vehicle + listing) |
| PUT | /seller/listings/{id} | update draft/active (ownership checked) |
| POST | /seller/listings/{id}/images/upload-urls | batch presigned PUT; then `POST .../images/confirm` |
| POST | /seller/listings/{id}/documents/upload-url | private bucket |
| POST | /seller/listings/{id}/submit | DRAFT→PENDING_REVIEW, validates completeness |
| POST | /seller/listings/{id}/pause, /resume, /mark-sold, /deactivate | |
| GET | /seller/listings?status= | |
| GET | /seller/dashboard | counts, views series, favourites |
| GET | /seller/enquiries, POST /seller/enquiries/{id}/reply | |
| GET | /seller/test-drives, PATCH /seller/test-drives/{id} | accept/decline |
| POST | /valuation/estimate 🔑 | AI price estimator, returns {low, mid, high, factors[], disclaimer} |

## Rent
| GET | /rentals 🔓 | `pickupCity, dropCity, from, to (ISO), category[], fuel[], transmission[], seats, minPrice, maxPrice, sort` (availability applied server-side) |
| GET | /rentals/{id} 🔓 | |
| GET | /rentals/{id}/availability?month= 🔓 | unavailable ranges (blackouts + confirmed bookings, no renter info) |
| POST | /rentals/{id}/quote 🔓 | from, to, pickupLocationId, dropLocationId → price breakdown |
| POST | /bookings 🔑 | create hold/request. Body: rentalId, from, to, locations. Header `Idempotency-Key`. Returns booking with `holdExpiresAt` |
| PUT | /bookings/{id}/driver 🔑 | name, phone, licence number; licence upload via `POST /bookings/{id}/licence/upload-url` |
| POST | /bookings/{id}/accept-terms 🔑 | |
| GET | /bookings, /bookings/{id} 🔑 | renter only |
| POST | /bookings/{id}/cancel 🔑 | returns refund preview first via `GET /bookings/{id}/cancellation-preview` |
| POST | /bookings/{id}/extensions 🔑 | |
| GET | /bookings/{id}/receipt 🔑 | PDF |
| POST | /bookings/{id}/reviews 🔑 | COMPLETED only |

## Rental partner [RENTAL_PARTNER]
| POST/PUT | /partner/rentals | create/update rental listing (+ images, documents via same upload-url pattern) |
| PUT | /partner/rentals/{id}/availability | blackout ranges |
| GET | /partner/requests, POST /partner/requests/{bookingId}/approve|reject | |
| POST | /partner/bookings/{id}/handover, /return | PICKUP → ACTIVE (odometer), return → COMPLETED |
| GET | /partner/bookings, /partner/earnings, /partner/dashboard | |
| GET | /partner/bookings/{id}/licence-url | presigned GET, only after CONFIRMED, audited |

## Payments
| POST | /payments/initiate 🔑 | bookingId → {orderId, amount, keyId}; amount computed server-side |
| POST | /payments/{id}/verify 🔑 | razorpay_order_id, payment_id, signature; server verifies and re-fetches status |
| GET | /payments/{id}, /payments?bookingId= 🔑 | |
| POST | /webhooks/razorpay 🔓 | `X-Razorpay-Signature` HMAC over raw body; idempotent |
| GET | /payments/config 🔑 | mode (`RAZORPAY_TEST`/`DEV_SIMULATED`) so UI can label it |

## Engagement
| GET | /notifications, POST /notifications/{id}/read, /notifications/read-all 🔑 | |
| CRUD | /saved-searches 🔑 | |
| GET | /me/search-history, DELETE | |
| GET | /reviews?targetType=&targetId= 🔓 | |
| WS | /ws (STOMP) | `/user/queue/notifications` |

## AI
| POST | /ai/search 🔓 | `{message}` → `{filters, listings, provider, fallbackUsed}` |
| GET | /recommendations 🔑 / 🔓 | personalised when logged in, otherwise popular |

## Admin [ADMIN] under `/admin`
Implemented in M1: `GET /admin/users?q=&role=&status=`, `GET /admin/users/{id}`, `POST|DELETE /admin/users/{id}/roles/{role}`, `POST /admin/users/{id}/suspend|reactivate`, `POST /admin/users/{id}/applications/{DEALER|RENTAL_PARTNER}/approve|reject`. Admins cannot change their own roles or status.

Planned: users (list, suspend, grant/revoke role) · partners/dealers (approve/reject) · listings moderation queue (`/admin/listings?status=PENDING_REVIEW`, approve, reject{reason}) · rental listings verification · documents (`/admin/documents/{id}` verify/reject, signed GET) · inspections (create, complete, criteria CRUD) · bookings, payments, refunds (`POST /admin/refunds`) · reports, complaints · reviews (hide/restore) · `/admin/analytics/summary` · `/admin/audit-logs`.

## Trust profile shape (in listing detail)
```json
"trust": {
  "inspectionScore": null,
  "facts": [
    {"key":"REGISTRATION","provenance":"VERIFIED","value":"..."},
    {"key":"ACCIDENT_DISCLOSURE","provenance":"SELLER_PROVIDED","value":"None declared"},
    {"key":"INSURANCE","provenance":"UNAVAILABLE"}
  ]
}
```

## Milestone 4 additions (implemented)
Public: `GET /api/v1/rentals`, `GET /rentals/{id}`, `GET /rentals/{id}/availability`, `POST /rentals/{id}/quote`.
Renter: `POST /bookings`, `GET /bookings`, `GET /bookings/{id}`, `PUT /bookings/{id}/driver`,
`POST /bookings/{id}/licence/upload-url|confirm`, `POST /bookings/{id}/accept-terms`,
`GET /bookings/{id}/cancellation-preview`, `POST /bookings/{id}/cancel`, `GET /bookings/{id}/receipt`.
Payments: `GET /payments/config`, `POST /payments/initiate`, `POST /payments/{id}/verify`, `POST /payments/{id}/dev/simulate` (dev gateway only).
Partner: `/partner/dashboard`, `/partner/rentals` (images, documents, blackouts), `/partner/bookings` (approve, reject, cancel, handover, return, licence).
Admin: `/admin/rentals` (document URL, approve, reject).

## Milestone 5 additions (implemented)
Notifications (auth): `GET /notifications?size=`, `GET /notifications/unread-count`, `POST /notifications/{id}/read`, `POST /notifications/read-all`.
Reviews: `GET /rentals/{id}/reviews` (public), `GET|POST /bookings/{id}/review` (renter of a COMPLETED booking, one per booking).
Webhook: `POST /payments/webhook/razorpay` (public, HMAC signature in `X-Razorpay-Signature`, idempotent by `X-Razorpay-Event-Id`).
`RentalSummary` now includes `ratingAvg` and `reviewCount`.

## Milestone 6 additions (implemented)
Admin: `GET /admin/overview` (counts, money flagged `simulated`, 14-day booking series; excludes demo data).

## Milestone 7 additions (implemented)
Insights (auth): `GET /insights/price-hint?modelId=&year=` returns `available`, `comparables`, `low`, `median`, `high`, `basedOnDemoData`, `note`. `GET /insights/recommendations?limit=` returns `personalised`, `basedOn`, `items` (listing summaries).
