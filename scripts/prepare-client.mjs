#!/usr/bin/env node
// Prepares the dev client's run folder before `./gradlew runClient`: no accessibility onboarding screen. (GUI scale 5 is set by the shared dev_util mod, ../dev_util.) Other options in run/options.txt are left alone.
//   node scripts/prepare-client.mjs           keep the existing worlds in run/saves
//   node scripts/prepare-client.mjs --fresh   delete run/saves first, so you start with no worlds
import { existsSync, mkdirSync, readFileSync, writeFileSync, rmSync } from 'node:fs';

const dir = 'run';
mkdirSync(dir, { recursive: true });
if (process.argv.includes('--fresh')) {
  rmSync(`${dir}/saves`, { recursive: true, force: true });
  console.log('Deleted run/saves (dev worlds only).');
}

const file = `${dir}/options.txt`;
const wanted = { onboardAccessibility: 'false' };
const lines = existsSync(file) ? readFileSync(file, 'utf8').split('\n').filter(Boolean) : [];
for (const [key, value] of Object.entries(wanted)) {
  const i = lines.findIndex((l) => l.startsWith(`${key}:`));
  if (i >= 0) lines[i] = `${key}:${value}`; else lines.push(`${key}:${value}`);
}
writeFileSync(file, lines.join('\n') + '\n');
console.log(`Set ${Object.entries(wanted).map(([k, v]) => `${k}=${v}`).join(', ')} in ${file}`);
