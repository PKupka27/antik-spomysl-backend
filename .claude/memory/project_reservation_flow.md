---
name: Reservation flow mechanics
description: How reservations work — status transitions, stock tracking, two-concept naming trap, and the double-booking bug
type: project
---

## Status transitions and stock tracking

- **NEW** → customer request; stock is NOT touched (`quantityToBook > 0`, `bookedQuantity = 0`)
- **CONFIRMED** → admin confirms; `handleConfirm` calls `updateProductsAfterStatusChange(CONFIRM)` which decrements `globalProduct.numberOfPieces` by `quantityToBook` and increments `globalProduct.bookedQuantity`. Also sets `dateConfirmed`.
- **WAITING_FOR_PAYMENT** → moves `bookedQuantity` (or `quantityToBook`) into `soldQuantity`; `numberOfPieces` decremented if from NEW
- **LENT** → sets product status to LENT, pieces treated as booked
- **CANCEL** → reverses booked + sold deltas back to `numberOfPieces`

**Why:** `globalProduct.numberOfPieces + bookedQuantity + soldPieces` should be constant; out-of-sync means some confirmation didn't go through `handleConfirm`.

## Two separate "unavailableProducts" concepts — do not confuse

1. **`Reservation.getUnavailableProducts()` (DTO field)** — admin workflow: admin marks products that are physically not found in the store. Handled by `removeUnavailableProducts()`. Restores stock for those products and removes them from the reservation.

2. **`getUnavailableProductCustomIds(Reservation)` (private method, `ReservationServiceImpl`)** — backend guard in `createNewReservation` only. Returns customIds of products whose global `ProductStatus` is BOOKED/SOLD/WITHDRAWN/LENT. Throws CONFLICT if non-empty.

**Why this matters:** code throughout the service uses `dto.getUnavailableProducts()` for the admin workflow. The private method is a separate availability gate with an unfortunately similar name.

## saveReservation does NOT change reservation status

`saveReservation` is a generic entity-save path. The frontend does NOT expose a way to change reservation status through it. Status changes only go through `changeReservationStatus(action)`, which dispatches to `handlers` (CONFIRM → `handleConfirm`, etc.).

**How to apply:** if a CONFIRMED reservation has `dateConfirmed: null`, the root cause is NOT a `saveReservation` bypass. Investigate other paths (direct MongoDB write, a bug in `handleConfirm` path, etc.).

## Double-booking root cause (unresolved)

Reservation `6a196b6ea61090ee9f434a9c` was CONFIRMED but had `dateConfirmed: null` and the global product k02353 remained FOR_SALE (`numberOfPieces=1`). Two CONFIRMED reservations existed for the same single-piece product.

- `dateConfirmed: null` in a CONFIRMED reservation means `handleConfirm` did NOT set it — this should be impossible via normal `changeReservationStatus(CONFIRM)` flow.
- Root cause not yet confirmed.

## Root cause confirmed (2026-05-31)

Commit `65dc144` ("fix reserfation bug") added a re-fetch + second `updateCommonFields` call in `changeReservationStatus` for CONFIRM action. This caused `removeUnavailableProducts` to run TWICE:
1. First time inside `handleConfirm` → removes unavailable products from outer dao
2. `updateProductsAfterStatusChange` runs (fetches fresh dao from DB — BEFORE outer dao was saved, so it still contains the product) → decrements numberOfPieces, sets BOOKED
3. Second `updateCommonFields` after re-fetch → `removeUnavailableProducts` runs AGAIN → restores numberOfPieces, sets FOR_SALE

Net effect: product looks available after confirmation. Second reservation can be created and confirmed.

## Fixes applied (2026-05-31)

Three changes to `ReservationServiceImpl`:

1. **`handleConfirm`**: added `reservationRepository.save(dao)` BEFORE calling `updateProductsAfterStatusChange`. This ensures the DB contains the cleaned-up reservation (unavailable products removed) before the inner fetch in `updateProductsAfterStatusChange`. This also fixes `dateConfirmed` — it is now persisted in the first save and survives all subsequent fetches.

2. **`changeReservationStatus` CONFIRM block**: removed second `updateCommonFields` call. It was added by `65dc144` to apply note/endOfReservation changes to the re-fetched dao, but the save in `handleConfirm` already persists those. Keeping it caused the double `removeUnavailableProducts` bug.

3. **`getUnavailableProductCustomIds`**: added cross-check against active reservations via `findActiveReservationsByProductId` as a safety net for any future out-of-sync state. Formula: `trueAvailable = numberOfPieces - max(0, activeBookedSum - globalBookedQuantity)`.

**`ReservationRepository`** also has a new method: `findActiveReservationsByProductId(String productId)` used by the cross-check.
