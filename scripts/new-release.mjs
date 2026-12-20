#!/usr/bin/env node
/**
 * 发布一个 GitHub Release 并上传 APK。
 *
 * 用法：
 *   GITHUB_TOKEN=ghp_xxx node scripts/new-release.mjs v3.3 release/daycheck-v3.3-release.apk release/notes/v3.3.md
 *
 * 为什么用 Node 而不是 PowerShell：Windows PowerShell 5.1 的 Invoke-RestMethod
 * 处理 UTF-8 中文正文时会按本地代码页编码，Release 正文里的中文会变成乱码、
 * 甚至直接被 GitHub 判为非法请求。Node 的 fetch 默认就是 UTF-8，不用折腾。
 */
import { readFile } from 'node:fs/promises';
import { basename } from 'node:path';

const [version, apkPath, notesPath] = process.argv.slice(2);
const repo = process.env.GITHUB_REPO || 'WJH-23108/Day-Check';
const token = process.env.GITHUB_TOKEN;

if (!version || !apkPath) {
  console.error('用法: node scripts/new-release.mjs <tag> <apk> [notes.md]');
  process.exit(1);
}
if (!token) {
  console.error('请先设置 GITHUB_TOKEN 环境变量');
  process.exit(1);
}

const api = 'https://api.github.com';
const headers = {
  Authorization: `Bearer ${token}`,
  Accept: 'application/vnd.github+json',
  'X-GitHub-Api-Version': '2022-11-28',
};

const notes = notesPath
  ? await readFile(notesPath, 'utf8')
  : `安装包：\`${basename(apkPath)}\``;

// 1) 创建 Release
const releaseRes = await fetch(`${api}/repos/${repo}/releases`, {
  method: 'POST',
  headers: { ...headers, 'Content-Type': 'application/json' },
  body: JSON.stringify({
    tag_name: version,
    target_commitish: 'main',
    name: `今儿打了吗 DayCheck ${version.replace(/^v/, '')}`,
    body: notes,
    draft: false,
    prerelease: false,
  }),
});
if (!releaseRes.ok) {
  const t = await releaseRes.text();
  console.error(`创建失败 ${releaseRes.status}: ${t}`);
  process.exit(1);
}
const release = await releaseRes.json();
console.log(`Release: ${release.html_url}`);

// 2) 上传附件
const apk = await readFile(apkPath);
const name = basename(apkPath);
const uploadRes = await fetch(
  `https://uploads.github.com/repos/${repo}/releases/${release.id}/assets?name=${encodeURIComponent(name)}`,
  {
    method: 'POST',
    headers: { ...headers, 'Content-Type': 'application/vnd.android.package-archive' },
    body: apk,
  },
);
if (!uploadRes.ok) {
  const t = await uploadRes.text();
  console.error(`上传失败 ${uploadRes.status}: ${t}`);
  process.exit(1);
}
const asset = await uploadRes.json();
console.log(`附件: ${asset.name}  ${(asset.size / 1048576).toFixed(2)} MB  ${asset.state}`);
