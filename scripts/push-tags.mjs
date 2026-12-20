#!/usr/bin/env node
/**
 * 一个一个推 tag，每个之间停一会儿。
 *
 * 用法：
 *   node scripts/push-tags.mjs                 # 推所有还没上远端的 tag
 *   node scripts/push-tags.mjs v3.2 v3.3       # 只推指定的
 *   node scripts/push-tags.mjs --delay 5000    # 自定义间隔（毫秒）
 *
 * 为什么要一个个推：
 * 一次 `git push --tags` 会在同一瞬间给远端发 N 个 ref 更新，
 * 容易撞上 GitHub 的并发写限制，表现为报错、或者部分 tag 明明推了却没上去。
 * 隔开之后每个都是独立的一次写入，失败了也只影响那一个，重试成本低。
 */
import { execFile } from 'node:child_process';
import { promisify } from 'node:util';

const run = promisify(execFile);

const args = process.argv.slice(2);
let delayMs = 2000;
const wanted = [];
for (let i = 0; i < args.length; i++) {
  if (args[i] === '--delay') {
    delayMs = Number(args[++i]) || 2000;
  } else {
    wanted.push(args[i]);
  }
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function git(...a) {
  const { stdout } = await run('git', a, { cwd: process.cwd() });
  return stdout.trim();
}

// 本地有、远端没有的 tag
async function pendingTags() {
  const local = (await git('tag', '-l')).split('\n').filter(Boolean).sort();
  if (wanted.length) {
    const missing = wanted.filter((t) => !local.includes(t));
    if (missing.length) {
      console.error(`本地没有这些 tag: ${missing.join(', ')}`);
      process.exit(1);
    }
    return wanted;
  }
  const remoteRaw = await git('ls-remote', '--tags', 'origin');
  const remote = new Set(
    remoteRaw
      .split('\n')
      .filter(Boolean)
      .map((l) => l.split('\t')[1]?.replace('refs/tags/', ''))
      // 去掉 ^{} 的行（annotated tag 的指向对象）
      .filter((t) => t && !t.endsWith('^{}')),
  );
  return local.filter((t) => !remote.has(t));
}

const tags = await pendingTags();
if (!tags.length) {
  console.log('没有需要推送的 tag。');
  process.exit(0);
}

console.log(`准备推 ${tags.length} 个 tag，间隔 ${delayMs}ms：${tags.join(', ')}`);
console.log('');

const failed = [];
for (let i = 0; i < tags.length; i++) {
  const t = tags[i];
  process.stdout.write(`[${i + 1}/${tags.length}] ${t} ... `);
  try {
    await git('push', 'origin', t);
    console.log('ok');
  } catch (e) {
    console.log('失败');
    failed.push({ tag: t, error: (e.stderr || e.message || '').trim() });
  }
  if (i < tags.length - 1) await sleep(delayMs);
}

console.log('');
if (failed.length) {
  console.log(`有 ${failed.length} 个没推上去：`);
  for (const f of failed) console.log(`  ${f.tag}: ${f.error}`);
  console.log('');
  console.log('重跑一次本脚本即可只补没上去的那些。');
  process.exit(1);
}
console.log(`全部 ${tags.length} 个 tag 已推送。`);
