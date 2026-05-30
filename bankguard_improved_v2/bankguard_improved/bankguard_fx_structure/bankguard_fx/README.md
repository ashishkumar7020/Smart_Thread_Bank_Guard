# BankGuard AI

BankGuard AI is a Java 17, JavaFX, Maven, MySQL and JDBC banking fraud monitoring system. The previous training-based fraud path has been removed. Fraud intelligence now comes from an AI API provider: OpenAI or Gemini.

## What Was Rebuilt

- Clean MySQL schema with `users`, `transactions`, `fraud_alerts`, and `audit_logs`
- HikariCP backed JDBC connection management
- BCrypt authentication, registration, role separation, session handling, logout
- Atomic transfer workflow with rollback on failed debit/credit
- AI API fraud analysis with prompt builder, async calls, timeout, retry, JSON parser, and stored prediction fields
- Customer dashboard for overview, money transfer, history, AI explanation, analytics, settings
- Admin dashboard for users, monitoring, AI analytics, alerts, audit logs, CSV reports
- Dataset-style transaction seed records matching the uploaded fields

## Requirements

- Java 17 or newer
- Maven 3.8+
- MySQL 8+
- OpenAI API key or Gemini API key or Groq API

## Database Setup

1. Start MySQL.
2. Run:

```sql
SOURCE C:/Users/Lenovo/OneDrive/Documents/New project/bankguard_improved_v2/bankguard_improved/bankguard_fx_structure/bankguard_fx/database/schema.sql;
```

3. Default DB config:

```text
BANKGUARD_DB_URL=jdbc:mysql://localhost:3306/bankguard_ai_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
BANKGUARD_DB_USER=root
BANKGUARD_DB_PASSWORD=
```

Set those environment variables if your MySQL username, password, host, or database URL differs.

## AI API Setup

OpenAI:

```powershell
$env:BANKGUARD_AI_PROVIDER="OPENAI"
$env:OPENAI_API_KEY="your_api_key"
$env:OPENAI_MODEL="gpt-4.1-mini"
```

Gemini:

```powershell
$env:BANKGUARD_AI_PROVIDER="GEMINI"
$env:GEMINI_API_KEY="your_api_key"
$env:GEMINI_MODEL="gemini-2.0-flash"
```

You can also put these values in `db.properties`:

```text
BANKGUARD_AI_PROVIDER=GEMINI
GEMINI_API_KEY=PASTE_REAL_KEY_HERE
GEMINI_MODEL=gemini-2.0-flash
```

If no key is configured, BankGuard still runs local rule-based fraud detection and explains that the AI API is unavailable.

## Run

```powershell
mvn clean javafx:run
```

## Sample Credentials

Admin:

```text
Email: admin@bankguard.com
Password: admin123
```

Customer accounts are seeded for analytics. You can create fresh customer accounts from the registration screen.

## Project Structure

```text
src/main/java/com/bankguard
  api          AI API clients, prompt builder, response parser
  config       Environment configuration
  database     HikariCP database manager
  dto          Prediction DTO
  model        User and transaction models
  repository   JDBC repositories with prepared statements
  security     BCrypt and session helpers
  service      Auth, admin, transaction and fraud analysis services
  ui           JavaFX screens and dashboards
database/schema.sql
```

## Dataset Notes

The transaction seed data uses the uploaded dataset fields:

`transaction_id`, `sender_account`, `receiver_account`, `amount`, `hour_of_day`, `is_new_receiver`, `is_blacklisted_receiver`, `transactions_last_10min`, `device_changed`, `amount_to_balance_ratio`, `risk_score`, `fraud_verdict`, `status`, `message`, `device_info`, `location`, `created_at`.

AI-specific fields are populated as part of the redesigned schema: `ai_prediction`, `ai_confidence`, `risk_level`, and `ai_reason`.
