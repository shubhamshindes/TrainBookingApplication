# Reservation, cancellation, and payment behavior

This guide describes what the current app implements. It is not an official railway policy and does not define statutory or operator-specific passenger rights.

## Seat reservation

Seats are reserved when the booking is confirmed. The app checks the current available-seat count and reduces that count by the number booked. A reservation records the train and seat count; the current train API does not provide a travel date or ticket fare.

## Cancellation

A signed-in user can cancel their own reservation from My bookings. The service removes the reservation and restores the reserved seats to the train's availability. The current app does not enforce a time cutoff or define an official cancellation deadline or window, so the assistant must not invent one.

## Payment and refunds

The payment page is a sandbox ledger. It lets a user record a positive amount in INR against a booking, but it does not charge a card or move money. The amount is entered by the user; it is not calculated from a fare.

For a successful sandbox transaction, the Issue refund action can change its ledger status to REFUNDED. This records a status change only; no money is returned. Cancelling a reservation does not trigger that action automatically.

## Information the app does not define

The app does not specify official cancellation deadlines, refund amounts, refund processing times, or customer-support contact details. When asked for these, explain that they are not defined here. You may still explain the in-app cancellation and sandbox-ledger actions above.
