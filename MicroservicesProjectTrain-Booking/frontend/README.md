# Trackline Angular frontend

Angular 21 application with dedicated routes and components for the train booking microservices in this repository.

The shared shell, home page, train search, booking history, account profile, train administration, user administration, sign-in, sign-up, and password reset each have their own component. Backend calls are grouped by auth, user, train, booking, and payment service.

## Run locally

1. Start the backend services and API gateway using the root project instructions.
2. In a terminal, open this directory and run npm install.
3. Run npm start, then open the local URL printed by Angular CLI (usually http://localhost:4200).

The development proxy forwards /api/* to the API gateway at http://localhost:8080, removing the /api prefix. This keeps browser requests same-origin during local development and avoids a separate CORS setup.

## Included flows

- Sign up, sign in, sign out, and password reset
- Search trains by origin and destination; refresh seat availability
- Reserve seats and view a passenger's bookings
- Update the signed-in profile
- Admin train and user management, including bulk cancellation of bookings for a train
- Sandbox payment ledger entries and refunds using the payment service

The train search, booking history, account, sign-in, sign-up, password reset, admin train operations, and admin user management are separate lazy-loaded routes.

The backend currently has no journey date, fare, or individual passenger cancellation fields. The interface explains those limits and does not treat the sandbox payment service as a card processor.

When the train service first starts against an empty catalog, it seeds eight starter routes once. Existing train catalogs are left as they are, and the starter routes do not return after an administrator deletes them.

## API assumptions

- Login returns a plain JWT string from POST /public/login.
- The client resolves the passenger ID and role through GET /user/getAllUsers, because the login response does not include user details.
- A successful booking is followed by a refresh of GET /bookings/user/{userId}, which provides booking IDs for payment-ledger actions.
- Removing a train first calls the service's bulk booking cancellation endpoint so reserved seats are restored before the train is deleted.
