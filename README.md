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

### Real QR code (Payment > QR code)
- The QR code is now real and scannable (`QrCode.java`, written for this project, no library). Scanning it shows the text "Paid".
- The text is `PaymentOptions.QR_TEXT`. Change it to show something else.

### Add extra nights (History) redesign
- Two calendar cards: **Check-out now → New check-out** (the new one is highlighted and updates as you change the number).
- Big number with round − / + buttons, plus quick picks: 1, 2, 3, 5, 7 nights (max 14).
- Price box: "₱1,500.00 × 2 nights" and the extra cost in large text. The main button shows the total, e.g. "Add 2 nights · ₱3,000.00".

### Book a reserved room in advance
- A room that is Reserved or Occupied now is no longer locked. Its card shows "Booked until Sat, 12 Dec · free from then" and the button reads **Book from 12 Dec**.
- Clicking it opens Book a Room with the check-in set to the first free night (keeping the number of nights you picked, or 1 night). Back-to-back bookings are skipped over (`HotelData.nextFreeDate`).
- Rooms under Maintenance or Unavailable stay locked.

### Tabs keep working after changing a booking
- Notifications (toasts) no longer catch clicks, so the Rooms / Book a Room tabs under them always respond.
- Each page refreshes on its own: if one page hits a problem, the others and the tabs still work. Any problem shows a short note and the full details are printed in the terminal.
- The receipt pop-up only takes the light/dark theme from the window (not its other style classes).

### Rooms and Book a Room are connected
- Both pages share the same check-in and check-out dates: change them on one page and the other follows.
- Pressing **Book** on a room saves it as your choice, even before you pick dates. When the dates are set it's selected in step 2 (filters that would hide it are cleared). If it's taken on those dates you're told when it's free, and it stays saved.
- The choice (dates + room) is saved per account, so it's still there after signing out and back in. It's cleared once the booking is sent or you start a new one.
- Pressing **Book** on the Rooms page opens Book a Room with that room added in step 2, even before any dates are picked ("Room 502 is added. Choose your dates in step 1 to book it."). The page scrolls to step 2 and the tile pulses.
- When a room is added from the Rooms page, its type and building chips in step 2 (e.g. **Single** + **Garden Wing**) are selected for you.

### Faster buttons and tabs
- Opening a tab refreshes only that page (before, every page was rebuilt on every click).
- The Rooms page keeps its room cards when nothing changed (same dates, filters and bookings) instead of rebuilding all 21, and it doesn't rebuild at all while hidden.

### Smoother everywhere
- Shadows use a faster blur (three-pass box instead of gaussian, large ones a bit smaller): the biggest cost when anything moves.
- The mouse light on room cards moves a ready-made spot instead of restyling the card on every mouse move.
- Hover lifts and page changes are drawn as cached pictures while they animate; page changes are a little quicker.
- Wheel scrolling glides for 280 ms instead of 450 ms, so it feels more direct.

### Smoother sign-in
- Signing in and out keeps the same window (same size and place) and plays a slow, smooth transition (about 1 second): the old screen gently zooms and fades away while the new one fades in and rises into place. The new screen is laid out under a picture of the old one first, so the animation doesn't stutter.
- Only the first page is built at sign-in; the other pages are built quietly one by one right after the screen appears (or when first opened), so sign-in doesn't freeze.
- The floating chat button sits further to the right (16 px from the window edge).

### Forgot password (working)
- **Forgot password?** on the sign-in screen opens a 3-step reset: 1) your username, 2) a 6-digit code, 3) a new password (typed twice, with a strength hint).
- No email server is connected, so the code is shown in a "Demo inbox" box in the window. Codes last 10 minutes; 3 wrong tries make a new code; "Send a new code" is there too.
- The new password works right away for any account (customers, staff, receptionists, admins, demo logins too) and is saved. The demo list on the sign-in screen shows the new password. The reset is written to the admin's Activity record.

### Customers can talk to a real receptionist
- The customer chat has a new first chip, **Talk to a receptionist**. Tapping it (or typing after it) sends the message to the front desk instead of the automatic helper. The chat says the request was sent, and the header shows "Waiting for a receptionist…".
- Receptionists (and the admin) see it under **Messages › Customers**, separate from **Team** (staff and management chats). Each customer chat shows **Waiting** until someone replies, then who is handling it. Tab labels show unread counts, and the Messages tab badge counts customer messages too.
- When a receptionist replies, the customer's chat header changes from "Front Desk" to that receptionist's name and job (e.g. **Carla Mendoza · Receptionist · Front desk**), and their replies show with their name.
- The conversation is saved. A customer sees new replies the next time they open the chat (it also checks every few seconds while open).
- Try it: sign in as **customer**, tap Talk to a receptionist, send a message, sign out; sign in as **receptionist**, open Messages › Customers and reply; sign in as **customer** again and open the chat.
- On the Messages page the assistant's chat button is no longer floating over the page: it sits at the top right of the open chat, next to the person's name. Other pages keep the round button in the corner.
- Every administrator (the demo admin and any admin account added under Accounts) sees **Messages › Customers** and can reply to customers.

### Make your own group chats
- Messages has a **Groups** tab for everyone (staff, receptionists, admin). **+ New group** asks for a name and the people (with search); you're added automatically. The group opens right away and is saved.
- Department chats stay under **Team**; customer chats under **Customers** (front desk and admin).
- The admin also sees every group they're not in, in a separate section **Other groups · admin view (read only)**: they can read them but not post, and they don't count as unread.
- **New message** (the + button) is redesigned: a "To:" row with removable name chips, a search box, and a list of people with their job, status and a tick. Pick one person to open a private chat, or several to make a group (a group name box appears). The button says what will happen, e.g. "Message Carla" or "Create group (4)". "+ New group" uses the same window.

### Chat list sections and deleting groups
- The chat list is split into headed sections so nothing is mixed: **Your department**, **Other departments · admin view**, **Direct messages** (Team tab); **Your groups**, **Other groups · admin view**, **Deleted groups · history** (Groups tab).
- **Delete group** (red, in the chat's header): the admin can delete any group; staff and receptionists only groups they made. Members lose the group, but its messages are kept: the admin finds them under **Deleted groups · history** (read only, tagged "Deleted", with who deleted it and when). Deleting is also written to the Activity record.
- The group's **⋯** button (top right of the chat, for the person who made the group and the admin) has: **Change group name**, **Add people**, **Remove people** (the maker always stays) and **Delete group**. Each change is shown in the chat (e.g. "Carla added Lea and Ivy.") and written to the Activity record.
- Admin: deleted groups are no longer in the normal Groups list. A small **↺ n** button next to **+ New group** opens the history (deleted groups, read only); **‹ Back to groups** returns.

### Team page (admin)
- A new **Team** tab in the admin's top bar (one tab). Inside, one selector bar: **Overview** and **Members** (plus a search box for members).
- **Overview**: one tile per department (Housekeeping, Front Desk (Reception), Kitchen & Restaurant, Maintenance & Security, Management) with how many are on duty, off and on leave, and their faces. Tap a tile to see its people.
- **Members**: everyone grouped by department, each department in its own area: name, job, shift and hours, daily rate, status, and a **Message** button. Each area also has **Group chat ›**.
- Team › Members rows now work exactly like the Dashboard's team list: the status pill is a menu (other statuses, Back to shift, Remove), plus **Set day off**, plus **Message**. Changes made on either page show on both.
- Dashboard team list: when more than 15 people match, only 15 are shown with a **See more (n more)** button (and **See less**).
- Sign-in lag fix: pressing Sign in first shows "Signing in…", then opens the workspace. During the transition only a picture of the old screen moves (zooms gently and dissolves); the new screen underneath is not scaled or buffered, so it can't stutter. The other pages are built only after the transition, one every ~0.16 s.

### Accounts page (admin)
- A new **Accounts** tab (accounts moved off the Dashboard; the Activity record stays there).
- Its own look, different from Team: a coloured counter strip (Administrators, Receptionists, Staff, Customers, Removed), a side list of **account types**, and a **table** (Name, Username, Type, Added, actions) with search.
- Each type is kept apart: pick Administrators, Receptionists, Staff, Customers, or All. **Removed** lists removed people with View / Restore / Delete.
- Actions: **+ New account**, **Set password** (the admin sets a new password for anyone), **Remove** (not your own account). Everything still goes to the Activity record.

### Month money summary, Accounts tweaks
- **This month** box (receptionist **Reservations** page, and the Dashboard for the receptionist and the admin): bookings, total amount, paid so far, still to pay, and **cancelled** (how many and how much), by check-in month. ‹ › change the month; "This month" jumps back.
- Accounts: **+ New account** now sits in the counters row, same pill size, at the far right. The page also shows the **Activity record** (same as the Dashboard, with Search and History).

### Records (receptionist tab, and the bottom of the admin's Reports)
- The month summary on top (‹ › to change month), then three lists for that month: **Cancelled** (guest name, account/contact, reservation, dates, what the booking was worth and **what they had paid**), **Payments** (who paid, when, how, how much), and **All bookings**. Search by guest, room or reservation number.
- Receptionist: new **Records** tab. Admin: the same Records section is added at the bottom of **Reports**.
- Admin: **Records** is now a red button in the top bar, right of the light/dark button. Records only shows when you press it (its own page); it's no longer at the bottom of Reports.

### Reservations page (receptionist) reorganised
- Three clear parts: a header (title + **+ Book reservation**), **This month** money, and one card with the list.
- The list card has filter chips with counts (All, Pending approval, Reserved, Checked In, Checked Out, Cancelled), a search box, and the actions for the selected booking (Approve request, Update / extend stay, Cancel booking) right above the table, showing which booking is selected.

### Reset customer chats (receptionist and admin)
- In **Messages › Customers**, an open customer chat has a red **End & reset chat** button. The customer goes back to the automatic helper (their chat says the front desk ended it) and can ask for a receptionist again.
- The old conversation is kept: the admin's Customers tab has a small **↺ n** button with the ended chats (read only, tagged "Ended", with who ended it and when). Receptionists can reset but don't see the history. Each reset is written to the Activity record.

### Search buttons and the staff chat assistant
- Every **Search** button (Accounts, Records, team list, activity history, info windows) now uses the same readable teal style.
- The hotel assistant chat (admin, receptionist, staff) knows the newer features: **This month** (bookings, total, paid, still to pay, cancelled), **Cancelled this month** (names and cancelled amounts), **Payments this month**, **Time off** (waiting and approved), **Customers waiting** for a receptionist, **Group chats**, and **Accounts** (admin). Quick-reply chips are set per role.
- Admin: next to the red **Records** button there is now a red **Reservations** button (shown on Reports, Reservations and Records). It opens the same Reservations page as the front desk (filters, search, approve, update, cancel with the new cancel window).

### Blocking accounts
- Admin › Accounts: every account (except your own) has **Block** / **Unblock**. Blocked accounts get a red "Blocked" tag and their own "Blocked" list and counter.
- A blocked person who signs in with the right password sees "This account is blocked" and the customer service number +63 12-1234-567-8910. Forgot password is also refused for them.
- Blocking keeps all data and bookings. Every block and unblock goes into the Activity record.

### Removing a customer cancels their bookings
- Removing a customer account cancels all their bookings that haven't checked in yet. The confirm dialog lists the booking numbers first, and the Activity record notes them. Restoring the account does not reopen them.

### Manager role (demo: manager / manager123)
Sofia Reyes, Operations Manager. Tabs: Dashboard, Rooms, **Manager hub**, Reports, Team, Messages, plus the ⌄ menu (Reservations, Records).
Like the admin, the manager can change staff statuses, set days off, answer time-off requests, edit room rates and write the announcement. Accounts stay admin-only.

**Manager hub (manager only):**
- **Monthly targets:** revenue, bookings and occupancy goals with progress bars, a marker for where the month should be, and On track / Behind tags. "Edit targets" changes them.
- **End-of-day report:** today's arrivals, departures, guests in house, occupancy, payments, approvals waiting, staff on duty, leave and open notes. Copy it, or share it to the Management group chat.
- **Weekly roster:** everyone's shift for each day of the week. Click a day to change it to Morning / Afternoon / Night / Day off, or back to usual. Changed days show a •.
- **Handover notes:** notes for the next shift with Normal / Important / Urgent priority. Mark them done or reopen them.
- **Leave & day-off requests:** at the top of the hub. Staff requests (sent from My work) show with a date card, a Leave or Day off tag, the reason and who covers. Approve or Decline; decided ones can be changed or put back to pending. The person gets a message, and the roster shows the day as Leave. A red pill in the header shows how many are waiting.
Roster changes, target changes and request decisions go into the Activity record.

### People reports (Reports page: admin and manager)
- **Front desk sales:** each receptionist's bookings (made or approved by them), their value, and the payments they took at the desk, with share bars and a "Top seller" badge. Bookings and payments are credited to whoever is signed in.
- **Records and Reservations** now show who handled each booking ("by Carla"). The Payments tab shows who collected the money.
- **Team performance:** every team member (customers not included), grouped by department: days worked out of scheduled days, leave days, attendance bar and a rating (Excellent / Good / Fair / Needs attention). It also shows front-desk sales and has a search box.
- **Returning customers:** guests with 2+ stays (matched by account, email or name). Shows stays, stays this year, nights, total value, last stay, and a Returning or Loyal guest (3+) tag.
- Sample data: the sample past stays are credited to the front desk team, and five sample return visits (ids 6051+) were added so the sections have data.

### Feedback
- **Customers:** Feedback tab. Rate 1 to 5 stars, pick a topic, optionally link a stay, and write a message. Replies from the hotel show under "Your feedback".
- **Staff:** Feedback tab. Send anonymous feedback to management. The name, username and time of day are **never saved** (only the date), so nobody can see who wrote it.
- **Receptionist:** Feedback tab. Reads guest feedback with every guest shown as "Anonymous customer", can reply and mark Seen or Resolved, and can send anonymous staff feedback.
- **Manager:** ⌄ › Feedback. Guest feedback and staff feedback, both anonymous.
- **Admin:** ⌄ › Feedback. Guest feedback **with the guest's name and username**, and staff feedback (still anonymous).
- Stats: average rating, totals, new, happy and unhappy. Filters: All / New / Seen / Resolved, plus search.
- **Chat bots:** the customer assistant explains how to give feedback ("Give feedback" chip). The staff assistant answers "feedback" with averages and the latest guest feedback, using the same name rules.
- **Messages › Feedback tab** (receptionist, manager, admin): feedback shows like a chat list, with a "Guest" or "Staff" tag, stars, a preview and a "New" badge. The tab shows how many are new. Click one to read it, reply to guests and mark it Seen or Resolved. The same name rules apply: only the admin sees guest names, and staff feedback is anonymous for everyone.
- Feedback is split into two groups: **Customers** and **Staff** (receptionists count as staff and send theirs the same way). In Messages › Feedback the list has a CUSTOMERS section and a STAFF section, each with a count. Feedback cards are more compact.

### Manager account actions (tracked by the admin)
- Manager hub › **Accounts** card:
  - **Create account** (staff, receptionist or customer) works straight away. Manager and admin accounts are admin-only.
  - **Unblock account** works straight away (any account except the admin's).
  - **Block a customer** works straight away.
  - **Request staff block**: blocking a team member needs the admin's approval (with a reason).
- Admin › Accounts › **Manager account activity** lists everything the manager did (green "Done by Sofia") and staff blocks waiting for approval (Approve or Decline). The admin also gets a chat message for each one, and everything goes in the Activity record. Passwords are never kept in the list.
