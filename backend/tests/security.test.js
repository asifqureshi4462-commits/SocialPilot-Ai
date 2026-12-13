const { test } = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const { encryptToken, decryptToken } = require("../src/utils/tokenCrypto");

test("AES-256-GCM token encryption round-trip preserves token and rejects tampering", () => {
  process.env.TOKEN_ENCRYPTION_KEY = crypto.randomBytes(32).toString("hex");
  const rawToken = "ya29.a0AfH6SM_test_oauth_token_12345";
  const encrypted = encryptToken(rawToken);

  assert.notEqual(encrypted.ciphertext, rawToken);
  const decrypted = decryptToken(encrypted.ciphertext, encrypted.ivHex, encrypted.authTagHex);
  assert.equal(decrypted, rawToken);

  assert.throws(() => {
    decryptToken(encrypted.ciphertext, encrypted.ivHex, "0".repeat(32));
  });
});
