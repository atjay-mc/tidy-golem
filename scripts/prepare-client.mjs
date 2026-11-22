#!/usr/bin/env node
// Prepares the dev client's run folder before `./gradlew runClient`: no accessibility onboarding screen. (GUI scale 5 is set by the shared dev_util mod, ../dev_util.) Other options in run/options.txt are left alone.
//   node scripts/prepare-client.mjs           keep the existing worlds in run/saves
//   node scripts/prepare-client.mjs --fresh   delete run/saves first, so you start with no worlds
//   node scripts/prepare-client.mjs --new-world [world] --run
//       duplicates a dev world into run/saves/tw_<minecraft_version> (for example tw_26.4-snapshot-9) and then
//       starts the client. A new Minecraft version upgrades a world for good, so the copy is the one to open. The world to
//       copy is `world` (a folder name in run/saves), or the most recently played one when no name is given. The original is
//       never touched and an existing copy is never overwritten. The copy has the same name in the world list as its folder. With no world to copy, nothing is created: make a new one in the game.
//       `--run` starts ./gradlew runClient from here, so a name given after `npm run client:new-world --` reaches this script.
import { spawnSync } from 'node:child_process';
import { gunzipSync, gzipSync } from 'node:zlib';
import { cpSync, existsSync, mkdirSync, readFileSync, readdirSync, rmSync, statSync, writeFileSync } from 'node:fs';

const dir = 'run';
const args = process.argv.slice(2);

/**
 * Sets the world's display name (the "LevelName" string in level.dat) so the world list shows the same name as the folder.
 * level.dat is gzipped NBT, and a string is a length plus bytes with nothing else depending on its size, so the one
 * "LevelName" string is patched in place. Returns false (and changes nothing) if it is not found exactly once.
 */
function setLevelName(world, name) {
  const file = `${world}/level.dat`;
  const nbt = gunzipSync(readFileSync(file));
  const key = Buffer.concat([Buffer.from([8, 0, 9]), Buffer.from('LevelName')]); // string tag, 9 character name
  const at = nbt.indexOf(key);
  if (at < 0 || nbt.indexOf(key, at + 1) >= 0) return false;
  const lengthAt = at + key.length;
  const oldLength = nbt.readUInt16BE(lengthAt);
  const value = Buffer.from(name, 'utf8');
  const length = Buffer.alloc(2);
  length.writeUInt16BE(value.length);
  writeFileSync(file, gzipSync(Buffer.concat([nbt.subarray(0, lengthAt), length, value, nbt.subarray(lengthAt + 2 + oldLength)])));
  return true;
}

/** Reads gzipped NBT into plain objects: compounds and strings are kept, every other tag is skipped (we only need Data.Version.Name). */
function readNbt(buffer) {
  let at = 0;
  const string = () => { const length = buffer.readUInt16BE(at); at += 2; const text = buffer.toString('utf8', at, at + length); at += length; return text; };
  const payload = (type) => {
    switch (type) {
      case 1: at += 1; return null;
      case 2: at += 2; return null;
      case 3: case 5: at += 4; return null;
      case 4: case 6: at += 8; return null;
      case 7: at += 4 + buffer.readInt32BE(at); return null;
      case 8: return string();
      case 9: { const item = buffer[at++]; const count = buffer.readInt32BE(at); at += 4; for (let i = 0; i < count; i++) payload(item); return null; }
      case 10: { const compound = {}; for (;;) { const tag = buffer[at++]; if (tag === 0) return compound; const name = string(); compound[name] = payload(tag); } }
      case 11: at += 4 + 4 * buffer.readInt32BE(at); return null;
      case 12: at += 4 + 8 * buffer.readInt32BE(at); return null;
      default: throw new Error(`unknown NBT tag ${type}`);
    }
  };
  const root = buffer[at++];
  string(); // the root name is empty
  return payload(root);
}

/** The Minecraft version that last saved the world (Data.Version.Name in level.dat), or undefined if it cannot be read. */
function levelVersion(world) {
  try { return readNbt(gunzipSync(readFileSync(`${world}/level.dat`)))?.Data?.Version?.Name; } catch { return undefined; }
}

/** Duplicates `requested` (or the newest world) as tw_<version>. Returns false if the named world does not exist. */
function newWorld(requested) {
  const version = /^minecraft_version=(.+)$/m.exec(readFileSync('gradle.properties', 'utf8'))?.[1]?.trim();
  if (!version) { console.log('No minecraft_version in gradle.properties: nothing copied.'); return true; }
  const saves = `${dir}/saves`;
  const target = `tw_${version}`;
  const worlds = existsSync(saves) ? readdirSync(saves).filter((name) => existsSync(`${saves}/${name}/level.dat`)) : [];
  // A world for this version exists when the folder is there (a copy not opened yet still says it is from the old version)
  // or when a world's saved version is already this one. Either way no second copy is made.
  const existing = worlds.find((name) => name === target || levelVersion(`${saves}/${name}`) === version);
  if (existing) { console.log(`A world for ${version} already exists ("${existing}"): no new copy made, open that one.`); return true; }

  let source = requested;
  if (source) {
    if (!worlds.includes(source)) {
      console.error(`No world "${source}" in ${saves}. Worlds there: ${worlds.join(', ') || '(none)'}`);
      return false;
    }
  } else {
    source = worlds.sort((a, b) => statSync(`${saves}/${b}/level.dat`).mtimeMs - statSync(`${saves}/${a}/level.dat`).mtimeMs)[0];
    if (!source) { console.log('No dev world to copy: create a new world in the game.'); return true; }
  }
  // Only the display name is changed afterwards: the version saved in level.dat stays the original's, so the game upgrades the copy when it is first opened.
  cpSync(`${saves}/${source}`, `${saves}/${target}`, { recursive: true, filter: (src) => !src.endsWith('session.lock') });
  console.log(`Copied world "${source}" to "${target}" for ${version}. Open the copy; the original stays as it was.`);
  if (setLevelName(`${saves}/${target}`, target)) console.log(`The world is called "${target}" in the game too.`);
  else console.log(`Could not set the in-game name; it keeps the name of "${source}". Rename it in the game if you like.`);
  return true;
}

mkdirSync(dir, { recursive: true });
if (args.includes('--fresh')) {
  rmSync(`${dir}/saves`, { recursive: true, force: true });
  console.log('Deleted run/saves (dev worlds only).');
}
if (args.includes('--new-world')) {
  const name = args.find((a) => !a.startsWith('--'));
  if (name && /[\\/]|^\.\.?$/.test(name)) { console.error(`"${name}" is not a world folder name.`); process.exit(1); }
  if (!newWorld(name)) process.exit(1);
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

if (args.includes('--run')) process.exit(spawnSync('./gradlew', ['runClient'], { stdio: 'inherit' }).status ?? 1);
