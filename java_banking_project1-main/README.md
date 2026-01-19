# Java Banking Application

A full-stack banking application built with Java (backend) and HTML/CSS/JavaScript (frontend). This project demonstrates a core banking system with user authentication, account management, beneficiary management, and fund transfers, powered by a MySQL database.

## Features

*   **User Authentication**: Secure registration and login functionalities.
*   **Dashboard**: View account overview and manage banking activities.
*   **Account Management**: Create and view multiple bank accounts.
*   **Beneficiaries**: Add and manage transfer beneficiaries.
*   **Fund Transfers**: Securely transfer funds between accounts.
*   **Transaction History**: Record of all transfers (database supported).

##  Technology Stack

*   **Backend**: Java (JDK 11+), `com.sun.net.httpserver` (Lightweight HTTP Server)
*   **Database**: MySQL (JDBC)
*   **Frontend**: HTML5, CSS3, Vanilla JavaScript
*   **Communication**: RESTful API (JSON)

##  Prerequisites

Before running the application, ensure you have the following installed:

1.  **Java Development Kit (JDK)**: Version 11 or higher.
2.  **MySQL Server**: A running instance of MySQL.
3.  **MySQL JDBC Driver**: The `mysql-connector-j` jar file (should be in the `lib` folder or classpath).

##  Setup & Installation

### 1. Database Setup
1.  Open your MySQL client (Workbench, CLI, etc.).
2.  Create a new database named `bankapp`:
    ```sql
    CREATE DATABASE bankapp;
    ```
3.  Configure the database credentials in `src/Bank/BankHttpServer.java` if they differ from the defaults:
    ```java
    private static final String JDBC_URL = "jdbc:mysql://localhost:3306/bankapp...";
    private static final String DB_USER = "bankuser";
    private static final String DB_PASS = "BankUserPass1!";
    ```
    *Note: The application will automatically create the required tables (`customers`, `accounts`, `beneficiaries`, `transactions`) on the first run.*

### 2. Compilation
Open a terminal in the project root directory and run:

**Windows (PowerShell):**
```powershell
mkdir bin -Force
javac -d bin -cp "lib/*;src" src/Bank/*.java
```

**Linux/Mac:**
```bash
mkdir -p bin
javac -d bin -cp "lib/*:src" src/Bank/*.java
```

### 3. Running the Backend
Start the Java HTTP server:

**Windows:**
```powershell
java -cp "bin;lib/*" Bank.BankHttpServer
```

**Linux/Mac:**
```bash
java -cp "bin:lib/*" Bank.BankHttpServer
```
You should see: `HTTP server started on http://localhost:8000`

### 4. Running the Frontend
You can serve the frontend files using a simple HTTP server (recommended) or by directly opening the files.

**Option A: Python Simple HTTP Server (Recommended)**
```bash
cd web_frontend
python -m http.server 5500
```
Then visit: `http://localhost:5500`

**Option B: Direct File Open**
Open `web_frontend/index.html` in your browser.

## 🔌 API Endpoints

The backend exposes the following REST endpoints:

*   **Auth**:
    *   `POST /api/auth/register` - Register a new user
    *   `POST /api/auth/login` - User login
*   **Customers**:
    *   `GET /api/customers` - List all customers
    *   `POST /api/customers` - Create a new customer profile
*   **Accounts**:
    *   `GET /api/accounts` - List all accounts
    *   `POST /api/accounts` - Create a new bank account
*   **Beneficiaries**:
    *   `GET /api/beneficiaries` - List beneficiaries
    *   `POST /api/beneficiaries` - Add a new beneficiary
*   **Transactions**:
    *   `POST /api/transactions/transfer` - Transfer funds between accounts

## Project Structure

```
├── bin/                 # Compiled Java classes
├── lib/                 # Dependencies (MySQL Connector)
├── src/
│   └── Bank/            # Java Source Code
│       ├── BankHttpServer.java  # Main Server & API Handlers
│       ├── AuthServiceImpl.java # Authentication Logic
│       └── ...
├── web_frontend/        # Frontend Source
│   ├── index.html       # Landing Page
│   ├── dashboard.html   # User Dashboard
│   ├── script.js        # Frontend Logic
│   └── styles.css       # Styles
└── README.md            # Project Documentation
```
