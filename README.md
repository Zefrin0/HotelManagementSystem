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

## Customer home page

The customer pages use a clean Apple Store-style design with neutral black, gray and white colors, a slim dark top bar, an icon row (room types, Book, My booking, Help), a centered intro with a colorful gradient headline, and a big rounded photo with a glass info strip. Below that are an availability search, clickable room-type tiles that filter the rooms, room cards, and a "Why stay with us" panel.

- Room photos: each room type has its own picture (`resources/room-single.jpg`, `room-double.jpg`, `room-deluxe.jpg`, `room-suite.jpg`). To give one room its own photo, add `resources/room-<number>.jpg` (for example `room-104.jpg`). Replace these files with real photos of your rooms whenever you have them.
- Room-type descriptions: edit `TYPE_TEXT` in `GuestHomePanel.java`.
- Check-in times and info text: edit the `infoItem(...)` lines in the same file.
- Colors: the `.theme-dark` and `.theme-light` blocks in `resources/hotel.css` define every color once. Change `-accent` there to change the button color.

### Rooms, buildings and perks

The sample data has 21 rooms in two buildings:
- **Garden Wing** (floors 1-2): rooms 101-106 and 201-205, with garden views. Room 205 is under maintenance.
- **Sky Tower** (floors 5-7): rooms 501-504, 601-604, 701 and 702, with city views and slightly higher rates.

The floor comes from the room number (503 is on floor 5). Floors 5 and up are the Sky Tower. Each room card shows its building and floor, a row of perk icons, and a **What's included ›** button. That button slides in a side panel with the room photo, location, price, every perk (pool, breakfast buffet, gym, minibar, spa voucher, airport pick-up and more) and a "Book this room" button. Perks grow with the room type. To change them, edit `perksFor(...)` and `perkDetail(...)` in `HotelData.java`.

### Book a Room, receipt and History

- **Book a Room** has three numbered steps (dates, room, your details) and a live summary on the right showing the chosen room's photo, building and floor, everything included, and the price × nights and total. The Confirm button shows the total.
- After booking, a green tick appears with the **receipt** (reservation number, guest, room and location, dates, perks, price and balance). It can be **saved** as a .txt file or **printed** (including "Print to PDF").
- **History** (previously Manage My Booking) lists every booking made by the signed-in customer, newest first, with status, dates, total and a Receipt button. Select a booking to update dates, request extra nights or cancel. Front-desk bookings can be added with the reservation number and email.
- **Moving lobby panel:** on the left of these pages, hotel lobby photos slowly zoom and fade between each other. Over them, live text shows what you're booking: "You're booking Room 503", the type, building and floor, dates, nights × rate and the total. After you confirm, it changes to "Room 503 is yours" with the reservation number.
- **Easy room picker:** in step 2, filter chips (room type and building) and a grid of small room tiles, cheapest first. Tap a tile to choose it.

### Requests, approval and payment

- **Step 4 "Requests"** on Book a Room: optional quick-pick chips (early check-in, late check-out, extra pillows, extra bed, baby crib, high floor, quiet room, airport pick-up, celebrating something) plus a free-text box. They appear on the receipt and in the staff Reservations table.
- Customer bookings are **requests**: they start as **Pending approval**. A receptionist approves them in **Reservations → Approve Request**. Staff-made bookings are approved straight away.
- The receipt shows **payment options only after approval**: **Card** (number, name, expiry and CVC are checked, and only the last 4 digits are kept), **QR code** (a sample e-wallet code), **Bank transfer** (sample account and a reference), or **At the front desk**. After paying, the receipt updates to "Fully paid" and shows how it was paid. This is a demo: no real money moves.

**Try it:** sign in as `customer` and book a room. Sign out, sign in as `receptionist`, open Reservations, select the booking and click Approve Request. Sign in as `customer` again, open History, and click "Receipt · Pay".

### Chat with the front desk

Customer pages have a round chat button in the bottom-right corner, like Messenger. The Help icon opens it too. It has message bubbles, a typing indicator, quick-reply buttons and a text box. Replies come from a simple built-in assistant that answers questions about check-in times, room prices, booking and changing or cancelling. Anything else gets a "the front desk will get back to you" reply. To change the answers, edit `answer(...)` in `ChatWidget.java`.

### Light and dark mode

The sun/moon button in the top bar switches modes with a crossfade. The choice is remembered on that computer. Staff pages keep their usual look.

### Effects

- The big rounded photo grows slightly as you scroll (like apple.com), the photo inside moves slower than the page, and the intro text fades.
- Clicking an icon in the icon row filters the rooms and glides down to them.
- The banner text appears line by line, and the info strip slides up.
- A light shine sweeps across the main buttons every few seconds.
- Sections rise in as you scroll to them, and pages fade in when you switch tabs.
- Room-type tiles and room cards pop in, lift on hover, show a soft glow that follows the mouse, and the room photos zoom slightly.

## Staff pages (receptionist and administrator)

Staff pages use the same Apple-style design as the customer side: the dark top bar with centered segmented tabs (Dashboard, Rooms, Reservations, Check-in / out, or Reports for administrators), the sun/moon light-and-dark switch, and full-width pages with rounded cards, clean tables, pill buttons and Apple-style pop-ups.

The **Dashboard** has a moving lobby banner with the date, a greeting ("Good afternoon, Front desk"), and quick buttons (Approve requests / Check guests in-out, or Manage rooms / View reports). Below it are tiles for total, available, reserved and occupied rooms, requests waiting for approval, and today's arrivals and departures. Recorded revenue is shown to administrators only.

### Staff member login (`staff` / `staff123`)

Signs in as **Lea Tan (Housekeeping)**, with two tabs:
- **My work:** a greeting, today's shift and whether she's on duty, her **daily rate**, **this week's schedule** (shifts, day off, approved absences, shifts she covers for others), **pay** (this period's sample payslip with days worked × daily rate, SSS / PhilHealth / Pag-IBIG and take-home, plus the last three pay days), and **absences & substitutes**. **Request time off** picks a date, a reason and a coworker to cover the shift (the **substitute**). The request goes to the admin, and the substitute gets a message.
- **Messages:** see below.

### Staff messages (all staff)

A Messenger-style **Messages** tab for admin, receptionist and staff: chats on the left (search, + for a new message, unread counts) and the open chat on the right (bubbles, day separators, typing dots). It includes:
- **One-to-one chats** with any team member. Chats between the demo logins are real and saved: **admin = Andrea Villanueva**, **receptionist = Carla Mendoza**, **staff = Lea Tan**. For example, sign in as staff and message Andrea, then sign in as admin to reply. Other team members reply automatically.
- **A group chat for every department:** Housekeeping (cleaners), Front Desk, Kitchen & Restaurant, Maintenance & Security, and Management. Each person only sees their own department's group. The **admin** can open every group to check on them (tagged "Admin view") and post in them too.
- The **Messages** tab shows the number of unread messages, for example "Messages (2)".

### Announcements

A bar at the top of every staff page shows the current announcement. The **admin** clicks **Edit** to write or clear it. Other staff can hide it for now. It is saved.

### Time-off requests

On the admin Dashboard, **Time-off requests** lists absences: **Approve** or **Decline**. The employee gets a message, and approved days show as **On leave** in the Team list and as absent on their schedule and payslip.

### Decision record

Every time-off request keeps a permanent record. Each line shows when, who, and what happened, for example "6 Dec 2026, 5:35 PM · Andrea Villanueva · Approved → Declined". Lines are added when an employee sends a request and whenever the admin approves, declines, changes a decision or moves it back to pending. The app has no way to edit or delete these lines, and they are saved with the rest of the data.
- **Admin:** each request has a **Record (n)** link that shows its history. The **Decision record** box lists the 12 latest changes across all requests.
- **Employee:** each request shows its **Last change**.

### Dashboard extras

- **Last 6 months:** two mini graphs, bookings and booking value. The line is green when going up and red when going down, and each shows this month's figure and ▲/▼ % versus last month.
- **Team:** the hotel staff with name, job, shift and hours, and whether each person is **On duty** (green), **Off duty** (gray) or **On leave** (orange), worked out from their shift and the current time. Filter with All / On duty / Off duty / On leave. **Administrators** can change anyone's status from the small menu on their status (On duty, Off duty, On leave, or Automatic (by shift)). Hand-set statuses are marked "Set by admin" and are saved. Receptionists can see the statuses but not change them. The team is sample data in `StaffData.java`; edit it to use your own.

### Staff assistant (chat)

Staff pages have a round chat button in the bottom-right corner ("Hotel Assistant"). You can type or tap a suggestion:
- **Find employees** by name or job: "find Carla", "search housekeeping", "who is the chef". It shows each person's job, shift and hours, and whether they are on duty.
- **Who's on duty / off duty / on leave?**
- **Revenue (administrators only):** "november revenue", "revenue last month", "revenue this month", "revenue march 2025", "revenue this year", "revenue 2026". Month answers include the number of bookings, the change versus the month before, and whether it was a HIGH, LOW or average month compared with that year's monthly average. Year answers include the best and lowest months and the change versus the previous year.
- **Pending requests, arrivals today, departures today, rooms.**

The answers come from `StaffAssistant.java` (the app's own data, no internet).

### Admin reports

**Reports** (administrators) has a year picker (‹ 2026 ›) and shows:
- **Booking revenue for the year** (with the change versus the previous year), bookings, nights sold, average per night, occupancy rate and cancellation rate. Booking revenue is what each non-cancelled booking is worth (rate × nights + fines), counted in the month the stay starts.
- A **stock-style chart** of booking revenue by month: the line is green when the year is trending up and red when it's trending down. Below it, a strip of months shows ▲/▼ and the % change from the month before. Click a month (on the strip or the line) to see its value, the change versus the previous month, and a **High / Low / Average month** verdict with an explanation (for example "23% below the monthly average… Lowest month of the year so far"). A month counts as High if it is at least 10% above the average of months with bookings, and Low if it is at least 10% below.
- A **bookings by month** area chart (hover a point for exact figures).
- A **revenue by room type** donut, a **rooms right now** donut, the **top 5 rooms** by revenue with bars, and the original "at a glance" figures.

To give the charts a few points, the app adds a small **sample history**: six one-night stays earlier this year (January, March, May, July, September and November), paid in full and worth **₱10,000** altogether. They have reservation numbers 6001 and up, and are not added when the automated tests run. The earlier, much bigger sample history (numbers 5001 and up) is removed automatically. To remove the sample stays, close the app, delete the `data` folder, and delete the `HotelData.ensureSampleHistory();` line in `Main.java`.

### Changing room status

On the **Rooms** page, admins and receptionists can click a room's status tag (Available, Reserved, Occupied or Maintenance) and pick a new one, for example **Maintenance** while a room is being repaired. Rooms under maintenance can't be booked. Changes are saved immediately. Bookings, check-ins and check-outs still update the status automatically.

## Sign-in options

- **Create an account** registers a new customer username and password. Like the other data, new accounts last until the app closes.
- **Show / Hide** reveals the typed password.
- **Demo accounts** are listed under the form; click one to fill in its username and password.
- **Remember me** keeps the username filled in next time (saved with Java Preferences on this computer).
- **Forgot password?** explains how to get help.

## Data storage

**Saving:** everything (rooms, bookings, payments, requests and created customer accounts) is saved to `data/hotel-data.dat` in the project folder when someone signs out, when the app closes, and right after a booking, approval or payment. It is loaded again when the app starts. To start over with the sample data, close the app and delete the `data` folder. Automated tests never use this file.


The current application stores room, reservation, payment, and fine data in Java `ArrayList` collections through `HotelData`. The records are saved to a file as described above. `Database.java` and the SQL file are included as database setup material, but the JavaFX screens are not yet connected to MariaDB.

## Sign-in screen background

The sign-in screen has a moving background: the photos crossfade as a slideshow with a slow zoom and pan, and soft warm lights float upward over them. The text and panels also slide in when the screen opens.

To change the background photo, copy your pictures into the `resources` folder and name them:

- `login-bg-1.jpg`
- `login-bg-2.jpg` (optional, adds a second slide)
- `login-bg-3.jpg` ... up to `login-bg-10.jpg` (`.png` also works)

With one photo, it zooms back and forth slowly. With two or more, they crossfade every 8 seconds. The project ships with `login-bg-1.jpg` (the hotel building photo); replace it with your own to change the background. If no `login-bg-*` files are present, `lobby.jpg` is used. Landscape photos at least 1600 px wide look best. To show a different part of a tall photo, change `FOCUS_Y` in `LoginBackground.java` (0 = top, 1 = bottom). Run `mvn clean javafx:run` after adding the photos.

## Demo logins

Customers and staff sign in on the same form. There is no role picker: the system recognises the username and opens the right workspace.

- Customer: `customer` / `customer123` (bookings are saved to the signed-in account and shown in History)
- Staff member: `staff` / `staff123` (Lea Tan, Housekeeping)
- Receptionist: `receptionist` / `reception123`
- Hotel Administrator: `admin` / `admin123`


## Notes

- Reservation dates use `YYYY-MM-DD` internally.
- The application prevents overlapping active reservations for the same room.
- A booking's nightly rate is captured when the reservation is created, so later room-rate changes do not alter an existing booking.
- The included `mvnw` wrapper can download Maven automatically; the first run requires an internet connection.

### Team list: Remove and Set day off (admin)
- The status pill (On duty / Off duty / On leave) is no longer a dropdown.
- **Remove** appears only on rows marked "Set by admin"; it takes away that status so the person goes back to their normal shift.
- **Set day off** opens a small form (date, reason, who covers). The day off is approved straight away, shows on the employee's schedule, adds an "Off …" tag, and sends a message to the employee and the substitute. It is written to the permanent decision record as "Day off set by admin".
- Changed decisions in the Time-off list now read **Approve / Decline / Back to pending** (no "instead").

### Status menu, activity record and accounts (admin)
- The status pill in the Team list is a small menu again, like the time-off tags: it only lists the *other* statuses, plus **Remove** on rows marked "Set by admin" (back to their normal shift).
- **Activity record** (Accounts card): every status change, every removed status, every day off the admin sets, and every account created or removed, with who did it and when. Lines are only ever added; the app has no way to edit or delete them. Saved with the rest of the data.
- **Accounts** (admin Dashboard): **New account** creates a Staff, Receptionist, Administrator or Customer login (name, username, password, job and shift). Staff-type accounts join the Team list and can sign in straight away. **Remove** deletes an added account. The four demo logins are marked *Demo* and can't be removed.

### Removing accounts, short records and History
- Removing an added staff account takes the person out of the whole system: team list, statuses, time-off requests, substitute slots and their one-to-one chats. Removed customers can no longer sign in (their past bookings stay in the revenue records).
- The Decision record and the Activity record show only the 5 latest lines. **History (n)** opens the full record, grouped by day, newest first (read-only).

### Remove anyone, keep their data, Staff / Customers tabs
- **Team list:** the status menu has **Remove** (red) for every team member except yourself. They disappear from the team list, time off, substitutes and chats, and any login they have stops working. "Back to shift" replaces the old status Remove.
- **Accounts:** tabs **Staff**, **Customers** and **Removed**. Every account has **Remove**, including the demo logins (except the one you're signed in with). A removed demo login also disappears from the login screen's demo list.
- **Removed tab:** everything about a removed person is kept (logins, job, shift, status, time off, chats; customers keep their bookings). **View data** shows it, **Restore** brings them back exactly as they were. Removing and restoring both go in the Activity record.

### Delete for good, Data tab and search
- **Removed tab:** each person now has **Delete**. It deletes them for good (no Restore): their time off and chats are dropped, and only an info sheet is kept.
- **Data tab:** the info sheets of deleted people and accounts (name, logins, job, shift, what they had when removed, who deleted them and when). **View info** opens it read-only.
- **Search:** a search box with a **Search** button above the account list works on every tab (name, username, job, or anything in the kept info). Each View data / View info window also has its own search box.

### Activity area redesign
- The **Data** tab is gone. A deleted person's info sheet now opens from their "Deleted …" line in the Activity record (**View info**).
- Records (Activity and Decision) are shown as a timeline: coloured dot, what happened in bold, time and who underneath, and a tag (Status, Time off, Accounts, Removed, Deleted).
- Under each record: **Search** and **History (n)**. Both open the full record with a search box + Search button, filter chips by kind, and days grouped as Today / Yesterday / date.
- Every record line that names a person has **View info: <name>** links (up to 2). Current staff show job, shift, rest day, status, daily rate, logins, group chat, time off and shifts they cover; customers show their login and bookings; removed people show their kept data (with Restore); deleted people show their info sheet.
- The Activity record now has its own card (**Activity**) under the Accounts card, instead of sitting inside it.
