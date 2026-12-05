import fs from 'node:fs/promises';
import path from 'node:path';

const output = path.resolve('test-results');
const result = JSON.parse(await fs.readFile(path.join(output, 'android-results.json'), 'utf8'));
const escape = value => String(value).replace(/[&<>"']/g, char => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
})[char]);
const rows = result.steps.map(step => `<section><h2>${escape(step.screen)} — ${escape(step.status)}</h2>
  ${step.error ? `<p>${escape(step.error)}</p>` : ''}
  <img src="${escape(step.screenshot)}" alt="${escape(step.screen)} screenshot"></section>`).join('\n');
const html = `<!doctype html><html lang="en"><meta charset="utf-8"><title>Purrfolio Android walkthrough</title>
<style>body{font:16px system-ui;max-width:900px;margin:auto;padding:24px;background:#fcf9ff;color:#292130}section{margin:32px 0;padding:20px;background:#f2ebf7;border-radius:16px}img{max-width:360px;width:100%;height:auto}h1,h2{color:#8051a8}</style>
<h1>Android walkthrough</h1><p>Device: ${escape(result.device)}. ${result.steps.filter(step => step.status === 'passed').length}/${result.steps.length} steps passed.</p>${rows}</html>`;
await fs.writeFile(path.join(output, 'android-report.html'), html);
console.log(path.join(output, 'android-report.html'));
