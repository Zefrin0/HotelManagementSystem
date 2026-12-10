# Hotel Management System

JavaFX hotel booking and front-desk application for CSIT228 Object-Oriented Programming 2.

## Roles and workflows

- **Customer:** browse rooms, check date availability, submit a reservation request, retrieve and manage bookings, view receipts, and pay after approval.
- **Receptionist:** view room availability, create and manage reservations, approve customer requests, check guests in and out, record payments, and add damage fines.
- **Hotel administrator:** use front-desk operations, manage rooms and rates, manage accounts, and view booking and revenue reports.

There is no manager or employee sign-in workspace in this version.

## Project layout

- `src/main/java` — Java application sources
- `src/test/java` — automated tests
- `resources` — stylesheets and images
- `database` — SQL schema and setup material
- `data` — local saved hotel data created while the app runs

## Requirements and run

- JDK 21 or newer
- Internet access for the first Maven build so Maven can download JavaFX and other dependencies

Open `pom.xml` as a Maven project in IntelliJ IDEA, or run:

```powershell
.\mvnw.cmd clean javafx:run
```

If Maven is installed, run `mvn clean javafx:run` instead.

## Demo logins

- Customer: `customer` / `customer123`
- Receptionist: `receptionist` / `reception123`
- Hotel administrator: `admin` / `admin123`

Customers can also create their own accounts from the sign-in screen.

## Data storage

Rooms, reservations, accounts, and related booking data are saved to `data/hotel-data.dat` when the application closes or a user signs out. The JavaFX screens use in-memory collections backed by this file. `Database.java` and `database/hotel_db.sql` are setup material; the screens are not connected to MariaDB.

## Notes

- Reservation dates use `YYYY-MM-DD` internally.
- The system prevents overlapping active reservations for the same room and allows back-to-back stays.
- A reservation keeps the nightly rate from the time it was created, so later room-rate changes do not change existing bookings.
