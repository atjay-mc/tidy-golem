#!/usr/bin/env node
// Release helper: bumps the version in gradle.properties, updates CHANGELOG.md from the commit messages since the last
// tag, commits ("chore(release): vX.Y.Z", no co-author line) and tags vX.Y.Z.
//
//   node scripts/release.mjs            auto: the highest commit type since the last tag decides
//   node scripts/release.mjs minor      force patch | minor | major
//   node scripts/release.mjs --dry      show what would happen, change nothing
//
// Commit types: feat! / BREAKING CHANGE -> major, feat -> minor, anything else (fix, docs, chore, test...) -> patch.
// The "+26.3" in the version is the Minecraft version and is kept as is.
import { execFileSync } from 'node:child_process';
import { readFileSync, writeFileSync, existsSync } from 'node:fs';

const dry = process.argv.includes('--dry');
const forced = process.argv.slice(2).find((a) => ['patch', 'minor', 'major'].includes(a));
const git = (...args) => execFileSync('git', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] }).trim();

const props = readFileSync('gradle.properties', 'utf8');
const match = props.match(/^version=(\d+)\.(\d+)\.(\d+)(\+.+)?$/m);
if (!match) throw new Error('No version=MAJOR.MINOR.PATCH+MC line found in gradle.properties');
const [, maj, min, pat, mc = ''] = match;

if (!dry && git('status', '--porcelain')) {
  console.error('Working tree has uncommitted changes. Commit or stash them first (or use --dry).');
  process.exit(1);
}

let lastTag = '';
try { lastTag = git('describe', '--tags', '--abbrev=0', '--match', 'v*'); } catch { /* no tag yet */ }
const range = lastTag ? `${lastTag}..HEAD` : 'HEAD';
const log = git('log', range, '--format=%s%x1f%b%x1e').split('\x1e').map((s) => s.trim()).filter(Boolean)
  .map((entry) => { const [subject, body = ''] = entry.split('\x1f'); return { subject: subject.trim(), body }; })
  .filter((c) => !c.subject.startsWith('chore(release)'));
if (log.length === 0) { console.error(`No new commits since ${lastTag || 'the start'}.`); process.exit(1); }

const typeOf = (c) => (c.subject.match(/^(\w+)(\([^)]*\))?(!)?:/) || [])[1] || 'other';
const breaking = (c) => /^\w+(\([^)]*\))?!:/.test(c.subject) || /BREAKING CHANGE/.test(c.body);
let bump = forced || (log.some(breaking) ? 'major' : log.some((c) => typeOf(c) === 'feat') ? 'minor' : 'patch');

let [M, m, p] = [Number(maj), Number(min), Number(pat)];
if (bump === 'major') { M++; m = 0; p = 0; } else if (bump === 'minor') { m++; p = 0; } else { p++; }
const next = `${M}.${m}.${p}`;
const tag = `v${next}`;

const groups = { feat: 'Added', fix: 'Fixed' };
const sections = {};
for (const c of log) {
  const title = groups[typeOf(c)] || 'Other changes';
  (sections[title] ||= []).push(c.subject.replace(/^\w+(\([^)]*\))?!?:\s*/, ''));
}
const date = new Date().toISOString().slice(0, 10);
let entry = `## ${next} (${date})\n`;
for (const title of ['Added', 'Fixed', 'Other changes']) {
  if (sections[title]) entry += `\n### ${title}\n${sections[title].map((l) => `- ${l}`).join('\n')}\n`;
}

console.log(`${maj}.${min}.${pat} -> ${next} (${bump}, ${log.length} commit${log.length === 1 ? '' : 's'} since ${lastTag || 'the start'})\n`);
console.log(entry);
if (dry) process.exit(0);

writeFileSync('gradle.properties', props.replace(match[0], `version=${next}${mc}`));
const old = existsSync('CHANGELOG.md') ? readFileSync('CHANGELOG.md', 'utf8').replace(/^# Changelog\s*/, '') : '';
writeFileSync('CHANGELOG.md', `# Changelog\n\n${entry}\n${old}`.trimEnd() + '\n');
if (existsSync('README.md')) { // keep the jar name in the README current
  const readme = readFileSync('README.md', 'utf8');
  writeFileSync('README.md', readme.replace(/-\d+\.\d+\.\d+(\+[\w.]+)\.jar/g, `-${next}$1.jar`));
}
git('add', '-A');
git('commit', '-m', `chore(release): ${tag}`);
git('tag', '-a', tag, '-m', tag);
console.log(`Committed and tagged ${tag}. Push with: git push && git push --tags`);
