# Trackline help

This guide describes the features currently available in the Trackline train-booking app. The assistant can explain these steps and read the signed-in user's current bookings or live train availability, but it cannot create or cancel a booking.

## Find a train

Open Find trains. Leaving from and Going to are optional route filters; station names can be entered or selected from the suggestions. Results show each train's name, train ID, source, destination, and currently available seats. Use Refresh seats on a train card to request its latest seat count. The current train API does not provide travel dates or fares.

## Reserve seats

Sign in, find the train, choose a seat count from one up to the number currently available, then select Book seats. The booking service checks availability and reserves the seats. A successful reservation appears in My bookings. If the selected count is no longer available, refresh the seat count and try again with a smaller number.

## Find or search your bookings

Open My bookings to see your reservation ID, train name and ID, route, and number of seats. Use the search box to find a reservation by train name, train ID, or reservation ID. The All, Pending, Paid, and Refunded filters group bookings by their payment-ledger status.

## Cancel a reservation

In My bookings, select Cancel reservation and confirm. The booking service removes the reservation and restores its seats to the train's availability. Cancellation does not automatically issue a payment refund. The app does not currently show a cancellation deadline or an official rail cancellation policy.

## Get live information

The assistant can look up live train and seat availability and show a summary of the signed-in user's current bookings. Use Find trains or My bookings to browse full details or make changes. Travel dates and fares are not returned by the current train API.
