# FoundYa: Item Matching & Community Exchange System

A desktop application designed for campus item matching, lost-and-found discovery, and peer-to-peer request exchanges. Developed as the semester project for **CS3004: Software Design & Analysis (SDA)** at **FAST National University of Computer & Emerging Sciences (FAST NUCES)**, Islamabad.

---

## Project Metadata
* **Course:** CS3004 Software Design & Analysis (SDA)
* **Instructor:** Prof. Majid Hussain
* **Authors:**
  * Aarez Absar (25I 0636)
  * Muhammad Saleh (25P 0718)
* **Semester:** Spring 2026
* **Institution:** FAST NUCES, Islamabad

---

## Key Capabilities

1. **User Authentication & Salted Password Security:**
   * User registration with phone, email, and password.
   * Cryptographic 16 byte per user salt + SHA 256 hashing.
   * Role based access control (Students vs Administrators).

2. **Lost & Found Hub:**
   * Report lost items with category, description, location, and photos.
   * Anti fraud challenge response security questions with hashed answers.
   * Administrative moderation queue before public catalog publication.
   * Claim submission with evidence notes and answer validation.
   * Match confirmation with authorized contact detail exchange.
   * Physical handover verification with 1 to 5 star ratings.

3. **Dispute Resolution & Governance:**
   * Possession dispute reporting and administrative arbitration.
   * Binding administrative rulings.

4. **Institutional Security & Audit Trail:**
   * Immutable audit logging for all mutations and logins.
   * Searchable activity history by action or target ID.
   * 1 click account flagging for review.
   * Administrative user directory with account suspension and reactivation.

5. **Community Request Board:**
   * Post wanted academic items with budget ranges and urgency tiers.
   * Automatic safety screening against prohibited keywords.
   * Peer offer submissions with proposed pricing and condition notes.
   * Offer acceptance with automatic rejection of competing offers.

---

## Technology Stack
* **Language & GUI:** Java 17+ with Java Swing (custom slate/navy theme).
* **Database & Persistence:** SQLite (embedded relational database with ACID compliance).
* **Drivers & Logging:** `sqlite-jdbc-3.45.1.0.jar`, `slf4j-api-1.7.36.jar`, `slf4j-nop-1.7.36.jar`.
* **Security:** `java.security.MessageDigest` (SHA 256), `java.security.SecureRandom`.

---

## How to Run the Application

### Option 1: Direct Batch Execution (Windows)
Double click `run.bat` or run in terminal:
```cmd
run.bat
```

### Option 2: Eclipse IDE
1. Open Eclipse IDE.
2. Go to **File > Import > Existing Projects into Workspace**.
3. Select this folder (`FoundYa`).
4. Right click `src/foundya/Main.java` > **Run As > Java Application**.

### Option 3: Manual Command Line
```cmd
javac -cp "lib/*;src" -d bin src/foundya/**/*.java
java -cp "bin;lib/*" foundya.Main
```

---

## Pre Configured Demo Accounts
| Role | Name | Email | Password |
| :--- | :--- | :--- | :--- |
| **Administrator** | Prof. Majid Hussain | `admin@fast.nu` | `admin123` |
| **Student (Owner)** | Aarez Absar | `aarez@fast.nu` | `aarez123` |
| **Student (Requester)**| Muhammad Saleh | `saleh@fast.nu` | `saleh123` |
| **Student (Finder)** | Hamza Ali | `hamza@fast.nu` | `hamza123` |
