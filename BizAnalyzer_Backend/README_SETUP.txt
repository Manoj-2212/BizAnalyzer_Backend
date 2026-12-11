BIZANALYZER BACKEND

IMPORTANT: This is the upgraded Spring Boot source based on the uploaded backend.
It retains the existing application structure and adds the current product/sale/data-initializer changes.

SETUP
1. Extract the folder.
2. Restore your TiDB values using environment variables or by editing src/main/resources/application.properties:
   DB_URL=jdbc:mysql://gateway01.ap-southeast-1.prod.aws.tidbcloud.com:4000/bizanalyzer?sslMode=REQUIRED&serverTimezone=UTC
   DB_USERNAME=<your TiDB username>
   DB_PASSWORD=<your TiDB password>
   JWT_SECRET=<long random secret>
   GROQ_API_KEY=<your Groq key>
   GROQ_MODEL=openai/gpt-oss-20b
3. Put your TiDB CA certificate at backend/certs/isrgrootx1.pem only if your existing JDBC/Java setup uses that file. The current JDBC URL uses sslMode=REQUIRED; certificate trust configuration may need to be set in the Java trust store depending on your JDK.
4. Import as an existing Maven project in STS, update Maven, then run BackendApplication.

DATA INITIALIZATION
DataInitializer creates admin/staff accounts if absent. It inserts 500 catalogue products only if the product table is empty, and 1,200 historical sales only if the sales table is empty. It does NOT merge seed products into a non-empty product table, and does NOT truncate existing data.
Default accounts created by the initializer: admin/admin123 and staff/staff123. Change these before public deployment.

SECURITY
The uploaded credentials have been placed in conversation. Rotate the TiDB password and Groq key before public deployment. Do not commit credentials to source control.

KNOWN SCOPE LIMITATIONS (do not mistake these for implemented features)
- Categories/subcategories are product fields, not separate category master records.
- Brand/supplier suggestions are derived from product values; dedicated supplier CRUD/purchase orders are not included.
- No full product-variant entity model, detailed stock movement ledger, refund workflow, or manager role has been added in this iteration.
- The seeded historical sales are illustrative records and are not genuine business transactions.
