# Hotel Management System

**Senior Developers — CSIT228 Object-Oriented Programming 2**

This project uses **JavaFX** for every application screen. The previous Swing screens have been replaced so the application does not mix Swing and JavaFX.

## Features

### Customer
- Browse rooms and view nightly rates
- Check room availability for selected dates
- Create a reservation
- Retrieve a booking using its reservation ID and email
- Update reservation dates before check-in
- Request additional nights
- Cancel a reservation before check-in

### Receptionist
- View the dashboard and room availability
- Create, update, and cancel reservations
- Check guests in and out
- Record payments
- Record room damage fines

### Hotel administrator
- View room and revenue summaries
- Add rooms
- Update room rates
- View occupancy and revenue reports

## Requirements

- JDK 21 or newer
- Internet access for the first Maven build so Maven can download JavaFX and other dependencies

## Open in IntelliJ IDEA

1. Extract the ZIP file.
2. Open the extracted `HotelManagementSystem` folder.
3. Open `pom.xml` as a Maven project.
4. Set the project SDK and Maven runner to JDK 21 or newer.
5. Reload Maven dependencies.
6. Run the Maven goal `javafx:run`.

## Run in VS Code

Open the project folder in VS Code, make sure the Java and Maven extensions are installed, then use the integrated terminal.

Windows:

```powershell
.\mvnw.cmd clean javafx:run
```

macOS / Linux:

```bash
./mvnw clean javafx:run
```

If Maven is already installed:

```bash
mvn clean javafx:run
```

## Data storage

The current application stores room, reservation, payment, and fine data in Java `ArrayList` collections through `HotelData`. The records are temporary and reset when the application closes. `Database.java` and the SQL file are included as database setup material, but the JavaFX screens are not yet connected to MariaDB.

## Demo staff credentials

- Receptionist: `receptionist` / `reception123`
- Hotel Administrator: `admin` / `admin123`

Customer access does not require a staff login.

## Notes

- Reservation dates use `YYYY-MM-DD` internally.
- The application prevents overlapping active reservations for the same room.
- A booking's nightly rate is captured when the reservation is created, so later room-rate changes do not alter an existing booking.
- The included `mvnw` wrapper can download Maven automatically; the first run requires an internet connection.
