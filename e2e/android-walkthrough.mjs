import { _android } from 'playwright';
import fs from 'node:fs/promises';
import path from 'node:path';

const output = path.resolve('test-results');
const screens = path.join(output, 'screens');
const steps = [
  ['01-pets', 'Pets', 'My Pets'],
  ['02-quick-log', 'Quick Log', 'Log care'],
  ['03-care-history', 'Care History', 'Care History'],
  ['04-timeline', 'Pet Timeline', 'Pet timeline'],
  ['05-passport', 'Pet Passport', 'Pet passport'],
  ['06-care-circle', 'Care Circle', 'Care Circle'],
  ['07-sitter-mode', 'Sitter Mode', 'Sitter Mode'],
  ['08-insights', 'Insights', 'Care insights'],
  ['09-login-password', 'Log In', 'Log In'],
];

await fs.mkdir(screens, { recursive: true });
const devices = await _android.devices();
const serial = process.env.ANDROID_SERIAL;
const device = serial ? devices.find(candidate => candidate.serial() === serial) : devices[0];
if (!device) {
  for (const candidate of devices) await candidate.close();
  throw new Error(serial ? `Android device ${serial} is not connected` : 'No Android device is connected');
}
const result = { device: device.serial(), startedAt: new Date().toISOString(), steps: [] };
try {
  // A fresh install can show the Android 13+ permission sheet over every preview screen.
  await device.shell('pm grant com.purrfolio.mco1 android.permission.POST_NOTIFICATIONS').catch(() => {});
  for (const [file, screen, expected] of steps) {
    const step = { screen, expected, screenshot: `screens/${file}.png`, status: 'passed' };
    try {
      await device.shell('am force-stop com.purrfolio.mco1');
      const launch = (await device.shell(`am start -n com.purrfolio.mco1/.MainActivity --es preview_screen ${JSON.stringify(screen)}`)).toString();
      if (/\b(Error|Exception):/.test(launch)) throw new Error(launch.trim());
      await device.wait({ text: new RegExp(expected, 'i') }, { timeout: 15000 });
      if (screen === 'Insights') await device.wait({ text: /.*care logs? this week.*/i }, { timeout: 10000 });
      if (screen === 'Log In') {
        await device.tap({ desc: 'Show password' });
        await device.wait({ desc: 'Hide password' }, { timeout: 5000 });
      }
    } catch (error) {
      step.status = 'failed';
      step.error = error.message;
      process.exitCode = 1;
    }
    try {
      await device.screenshot({ path: path.join(screens, `${file}.png`) });
    } catch (error) {
      step.status = 'failed';
      step.error = `${step.error || ''} Screenshot: ${error.message}`.trim();
      process.exitCode = 1;
    }
    result.steps.push(step);
    console.log(`${step.status === 'passed' ? 'PASS' : 'FAIL'} ${screen}`);
  }
} finally {
  result.finishedAt = new Date().toISOString();
  await fs.writeFile(path.join(output, 'android-results.json'), JSON.stringify(result, null, 2));
  await Promise.race([
    Promise.allSettled(devices.map(candidate => candidate.close())),
    new Promise(resolve => setTimeout(resolve, 3000)),
  ]);
  // Playwright's experimental Android driver can keep a transport open after close().
  process.exit(process.exitCode || 0);
}
