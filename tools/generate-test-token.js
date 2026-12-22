#!/usr/bin/env node
/**
 * Generate a local HS256 bearer token for API testing.
 *
 * Usage:
 *   node tools/generate-test-token.js <username> [role]
 *
 * Examples:
 *   node tools/generate-test-token.js Admin Admin
 *   node tools/generate-test-token.js 1WZ286 Supervisor
 *   node tools/generate-test-token.js 1WZ469 Employee
 *
 * The script reads AUTH_JWT_SECRET from backend/.env. The token is printed to
 * stdout; the secret is never printed. The API resolves the real role from
 * dbo.UserDetails, except when the token role is Admin.
 */
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const root = path.resolve(__dirname, '..');
const envPath = path.join(root, 'backend', '.env');

function readEnv(file) {
  const values = {};
  if (!fs.existsSync(file)) return values;
  for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith('#') || !trimmed.includes('=')) continue;
    const index = trimmed.indexOf('=');
    values[trimmed.slice(0, index).trim()] = trimmed.slice(index + 1).trim();
  }
  return values;
}

const username = process.argv[2];
const role = process.argv[3] || 'Employee';
if (!username) {
  console.error('Usage: node tools/generate-test-token.js <username> [role]');
  process.exit(1);
}

const env = readEnv(envPath);
const secret = env.AUTH_JWT_SECRET;
if (!secret || secret.length < 32) {
  console.error('AUTH_JWT_SECRET is missing or shorter than 32 characters in backend/.env');
  process.exit(1);
}

const base64url = (value) => Buffer.from(value).toString('base64url');
const now = Math.floor(Date.now() / 1000);
const header = base64url(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
const payload = base64url(JSON.stringify({
  sub: username,
  uid: 'test',
  role,
  iat: now,
  exp: now + 3600,
}));
const signature = crypto
  .createHmac('sha256', secret)
  .update(`${header}.${payload}`)
  .digest('base64url');

process.stdout.write(`${header}.${payload}.${signature}`);
