require("dotenv").config();
const { pool, runMigrations } = require("./db");

(async () => {
  try {
    await runMigrations();
    console.log("SocialPilot AI PostgreSQL migrations applied successfully.");
    await pool.end();
  } catch (err) {
    console.error("Migration failed:", err);
    process.exit(1);
  }
})();
