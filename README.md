# Vehicle Management System — Backend

The VMS backend is a Spring Boot REST API for managing vehicle fleet records. It provides CRUD operations, request validation, consistent application-level error responses, and database health information.

## Features

- **Vehicle REST API**
  - Create and update vehicles using the existing JSON contract or multipart JSON plus optional documents.
  - List, retrieve by ID or vehicle number, download/delete individual documents, and delete vehicles.
  - Normalize vehicle numbers by trimming whitespace and converting them to uppercase.
  - Reject duplicate VINs and vehicle numbers during create and update.
  - Preserve existing vehicle documents on updates that do not include new files.
- **Driver REST API**
  - Create drivers with `POST /api/drivers` using a JSON `driver` part and optional repeated `documents` parts.
  - Update driver profiles and assignments with `PUT /api/drivers/{driverId}` using the same multipart contract.
  - List, retrieve, and delete driver profiles and individual documents.
  - Keep driver-to-vehicle assignments synchronized when a driver or vehicle is reassigned.
  - Reject duplicate license numbers and validate uploaded PDF and common image formats.
  - Store document metadata in the database and document contents in private local file storage.
- **Maintenance REST API**
  - Schedule service records against registered vehicle IDs, list them by status, update individual fields, and delete records.
  - Preserve vehicle name, plate, and type on each service record for display.
- **Authentication**
  - Register users with BCrypt-hashed passwords and authenticate with signed, expiring JWT bearer tokens.
  - Require a valid JWT for all `/api/**` endpoints except sign-up, sign-in, and `/api/health`.
  - Public sign-up currently creates full-access `ADMIN` accounts, as intended for this deployment.
- **Vehicle data**
  - Stores vehicle number, company, type, brand, model, status, VIN, model year, fuel type, mileage, assigned driver, department, last service date, and notes.
- **Validation and error handling**
  - Validates required fields and configured field-length limits.
  - Returns structured error responses for validation errors, duplicates, missing vehicles, and bad requests.
- **Database health**
  - `GET /api/health` checks the configured datasource and reports database product and driver details.
  - Spring Boot Actuator health and info endpoints are enabled.
- **Persistence and testing**
  - Spring Data JPA/Hibernate persistence.
  - Includes controller, service, repository, database-health, and CRUD integration tests. The CRUD integration test uses an in-memory H2 database.
- **Frontend integration**
  - CORS is configured for API requests from the frontend. Restrict allowed origins for production.

## Technology Stack

- Java 17.
- Spring Boot 3.3.5.
- Spring Web / Spring MVC.
- Spring Data JPA and Hibernate.
- Jakarta Bean Validation.
- Spring Boot Actuator.
- Maven.
- JDBC drivers for H2, MySQL, PostgreSQL, and Microsoft SQL Server.
- JUnit, Mockito, and Spring Boot Test.

## API Endpoints

| Method | Endpoint | Purpose | Typical responses |
|---|---|---|---|
| `GET` | `/api/vehicles` | List all vehicles | `200 OK` |
| `GET` | `/api/vehicles/{id}` | Retrieve a vehicle by ID | `200 OK`, `404 Not Found` |
| `GET` | `/api/vehicles/by-number/{vehicleNumber}` | Retrieve a vehicle by vehicle number | `200 OK`, `404 Not Found` |
| `POST` | `/api/vehicles` | Create a vehicle (JSON or multipart) | `201 Created`, `400 Bad Request`, `409 Conflict`, `413 Payload Too Large` |
| `POST` | `/api/drivers` | Create a driver with optional documents | `201 Created`, `400 Bad Request`, `409 Conflict`, `413 Payload Too Large` |
| `PUT` | `/api/drivers/{driverId}` | Update a driver profile, assignment, and optional documents | `200 OK`, `400 Bad Request`, `404 Not Found`, `409 Conflict`, `413 Payload Too Large` |
| `GET` | `/api/drivers` | List drivers with document metadata | `200 OK` |
| `GET` | `/api/drivers/{driverId}` | Retrieve a driver profile and document metadata | `200 OK`, `404 Not Found` |
| `DELETE` | `/api/drivers/{driverId}` | Delete a driver profile and its documents; unassign its vehicle | `204 No Content`, `404 Not Found` |
| `POST` | `/api/drivers/{driverId}/documents` | Add documents to an existing driver (multipart `documents`) | `200 OK`, `404 Not Found` |
| `GET` | `/api/drivers/{driverId}/documents/{documentId}` | Display an owned driver document inline | `200 OK`, `404 Not Found` |
| `DELETE` | `/api/drivers/{driverId}/documents/{documentId}` | Delete one driver document | `204 No Content`, `404 Not Found` |
| `PUT` | `/api/vehicles/{id}` | Update a vehicle (JSON or multipart) | `200 OK`, `400 Bad Request`, `404 Not Found`, `409 Conflict`, `413 Payload Too Large` |
| `GET` | `/api/vehicles/{vehicleId}/documents/{documentId}` | Download an owned vehicle document | `200 OK`, `404 Not Found` |
| `DELETE` | `/api/vehicles/{vehicleId}/documents/{documentId}` | Delete one vehicle document | `204 No Content`, `404 Not Found` |
| `DELETE` | `/api/vehicles/{id}` | Delete a vehicle and its documents | `204 No Content`, `404 Not Found` |
| `POST` | `/api/maintenance` | Schedule service for a registered vehicle | `201 Created`, `400 Bad Request`, `404 Not Found` |
| `GET` | `/api/maintenance` | List service records; optional `status` filter (`SCHEDULED`, `IN_WORKSHOP`, `COMPLETED`, `STARTED`, `IN_PROGRESS`) | `200 OK`, `400 Bad Request` |
| `PATCH` | `/api/maintenance/{id}` | Update supplied service fields or status | `200 OK`, `400 Bad Request`, `404 Not Found` |
| `DELETE` | `/api/maintenance/{id}` | Delete a service record | `204 No Content`, `404 Not Found` |
| `POST` | `/api/auth/signup` | Create an account | `201 Created`, `400 Bad Request`, `409 Conflict` |
| `POST` | `/api/auth/signin` | Verify credentials and issue a JWT | `200 OK`, `400 Bad Request`, `401 Unauthorized` |
| `GET` | `/api/auth/me` | Return the current authenticated account | `200 OK`, `401 Unauthorized` |
| `GET` | `/api/health` | Check application database connectivity | `200 OK`, `503 Service Unavailable` |

Validation errors use HTTP `400`, duplicate vehicle numbers use `409`, and missing vehicles use `404`. Error bodies include a status and error description; additional fields provide field errors or vehicle details when applicable.

### Maintenance service records

Create a scheduled service with `POST /api/maintenance`. `vehicleId` must refer
to an existing fleet vehicle; vehicle display details are included in the saved
record response.

```json
{
  "vehicleId": 42,
  "serviceType": "Brake Inspection",
  "plan": "Inspect and replace worn pads",
  "dueDate": "2026-12-10",
  "workshop": "Northside Fleet Service",
  "notes": "Call before starting"
}
```

New records start with status `SCHEDULED`. Use `PATCH /api/maintenance/{id}` to
update one or more fields. Supported statuses are `SCHEDULED`, `STARTED`,
`IN_PROGRESS`, and `COMPLETED`; the `IN_WORKSHOP` GET filter includes both
`STARTED` and `IN_PROGRESS`. Omitting fields from a PATCH preserves their
current values.

### Authentication and JWT configuration

Set `JWT_SECRET` in the backend environment before starting the application.
It must be at least 32 characters and must be kept private. For example, in
PowerShell generate a random secret with:

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
[Convert]::ToBase64String($bytes)
$rng.Dispose()
```

Set the generated output as `JWT_SECRET`; do not commit it to source control or
ship it in the frontend. `JWT_EXPIRATION_MS` optionally changes token lifetime
(default eight hours). Sign-in returns a bearer token; send it as
`Authorization: Bearer <token>` on application API requests. The Flutter app
stores it using platform secure storage and removes it on logout. Passwords are
never stored by the frontend.

**Public registration currently grants every new account ADMIN access.** Anyone
able to reach the sign-up endpoint can create an account with access to all
authenticated VMS APIs. Restrict registration or add administrator approval
before deploying this configuration to a public environment.

### Example Request

```json
{
  "vehicleNumber": "ABC-123",
  "company": "Datavvy",
  "type": "Van",
  "brand": "Ford",
  "model": "Transit",
  "status": "ACTIVE",
  "vin": "EXAMPLEVIN1234567",
  "year": 2024,
  "fuelType": "DIESEL",
  "mileage": 12000,
  "assignedDriver": "Alex Morgan",
  "assignedDriverId": 17,
  "department": "Operations",
  "lastServiceDate": "2025-01-15",
  "notes": "Example vehicle record"
}
```

### Vehicle document uploads

The JSON `POST` and `PUT` endpoints remain available for existing clients.
For multipart requests, use a `vehicle` part with `Content-Type:
application/json` and zero or more repeated `documents` file parts. Example
vehicle fields and enum values:

```json
{
  "vehicleNumber": "ABC-123",
  "company": "Datavvy",
  "type": "ELECTRIC_TRUCK",
  "brand": "Ford",
  "model": "Transit",
  "status": "IN_TRANSIT",
  "vin": "1FTFW1ED4NFC12341",
  "year": 2024,
  "fuelType": "ELECTRIC",
  "mileage": 12000,
  "assignedDriver": "Unassigned",
  "assignedDriverId": null,
  "department": "Operations",
  "lastServiceDate": "2025-01-15",
  "notes": ""
}
```

In Postman, choose **Body → form-data**. Add `vehicle` as a file part using a
`.json` file (so the part is sent as `application/json`). Omit `documents` to
create/update without uploads. To attach several files, add repeated file rows
with the same key `documents`. When updating, omitting that key preserves
existing documents; use `DELETE /api/vehicles/{vehicleId}/documents/{documentId}`
to explicitly remove one.

Uploads accept PDF, JPEG, PNG, GIF, or WEBP based on file signature and matching
extension. Vehicle responses include safe metadata and a relative download URL;
document bytes are served through the vehicle/document-scoped API route, never
from the static web root. This project currently has no authentication layer,
so the route follows the same access model as the existing vehicle APIs and
must be protected by authentication before serving sensitive documents in
production.

### Create a Driver

Send `POST /api/drivers` as `multipart/form-data`. The `driver` part must have
`Content-Type: application/json`; include zero or more files using the same
`documents` field name. Supported document formats are PDF, JPEG, PNG, GIF, and
WEBP. The server verifies file signatures instead of trusting the submitted MIME
type and filename extension.

Example `driver` part:

```json
{
  "fullName": "John Smith",
  "licenseNumber": "DL-12345",
  "licenseClass": "B",
  "licenseExpiryDate": "2027-12-31",
  "phone": "01700000000",
  "email": "john@example.com",
  "department": "Operations",
  "status": "ACTIVE",
  "assignedVehicleId": null,
  "assignedVehiclePlate": null,
  "assignedVehicleName": null,
  "yearsExperience": 5,
  "notes": "Experienced commercial driver"
}
```

Driver assignment can be provided through `assignedVehicleId` when creating or
updating a driver. Vehicle create/update requests can instead use
`assignedDriverId`. Assigning a driver already assigned elsewhere moves that
driver; assigning a different driver to an occupied vehicle replaces the
previous assignment. Both resources return the synchronized assignment in
their API responses.

Use `PATCH /api/drivers/{driverId}` with an `application/json` body to update
only supplied driver fields. Omitted fields are preserved. For example,
`{"assignedVehicleId": 42}` moves a driver to vehicle 42 and clears the old
vehicle's assignment; `{"assignedVehicleId": null}` unassigns the driver and
sets the vehicle back to `Unassigned`. The response contains the updated driver.

Driver and vehicle documents are stored in the configured private Supabase
Storage bucket. Set `SUPABASE_URL`, `SUPABASE_STORAGE_BUCKET`, and
`SUPABASE_SECRET_KEY` in the backend environment. Create the bucket in Supabase
before uploading; never expose the secret key to clients or commit it to source
control.

Set
`VMS_DOCUMENT_MAX_SIZE_BYTES` (or the legacy
`VMS_DRIVER_DOCUMENT_MAX_SIZE_BYTES`) to change the per-file limit (default
10 MiB), and `VMS_MULTIPART_MAX_REQUEST_SIZE_BYTES` to change the total request
limit (default 30 MiB). Database and object-storage operations are not atomic
together; the service rolls back database writes and attempts to remove newly
uploaded objects if a request fails. Previously uploaded files in local storage
must be migrated to Supabase, or their database records will point to objects
that are not in the bucket.

To display a driver's uploaded document inline in a browser, request
`GET /api/drivers/{driverId}/documents/{documentId}`. The document must belong
to the specified driver; the response uses the stored content type and filename.
Use `DELETE /api/drivers/{driverId}/documents/{documentId}` to remove the
document metadata and stored file. The document must belong to the specified
driver.
Use `DELETE /api/drivers/{driverId}` to remove a driver profile, its stored
documents, and its vehicle assignment.
Driver and document routes currently have no authentication. Protect them
before allowing access to sensitive data in production.

## Getting Started

### Prerequisites

- JDK 17.
- A database server if not using the default H2 database.

### Run the API

From the backend project directory:

```powershell
.\mvnw.cmd spring-boot:run
```

The API listens on port `8080` by default. Check database connectivity at `http://localhost:8080/api/health`.

### Run Tests

```powershell
.\mvnw.cmd test
```

## Deploy to Render with Docker

The backend runs on Java 17. Render's native runtimes do not include Java, so deploy it as a Docker Web Service.

1. Keep `Dockerfile` at the repository root and create a Render **Web Service** using the **Docker** runtime.
2. Set the Dockerfile path to `./Dockerfile` and the Docker build context to `.`. Leave the root directory blank when the backend repository itself is connected.
3. Set the health check path to `/api/health`.
4. Add `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and optionally `DB_DRIVER` as Render environment variables. Do not commit or import a local `.env` file into the Docker image.
5. Deploy and verify `https://<render-service-host>/api/health` reports the database as connected.

The container uses Render's `PORT` environment variable when provided and defaults to port `8080` for local container runs. The Docker build skips test execution; run `.\mvnw.cmd test` separately before deployment.