import { homedir } from 'node:os';
import { join } from 'node:path';
import type { E2EConfig } from 'e2e';
import { mobile } from '@e2e-dev/mobile';

// Run our own agent-device daemon. The default state dir (~/.agent-device) is
// shared with other tools on this machine that run an older agent-device, and
// a version mismatch makes the client try to replace their daemon.
process.env['AGENT_DEVICE_STATE_DIR'] ??= join(homedir(), '.agent-device-e2e');

// Pinned to the emulator by serial. Without `device`, the engine pools every
// booted Android device, which includes any phone attached over adb.
export const EMULATOR = 'emulator-5554';
export const APP_ID = 'com.vijayabaskar.nlauncher.debug';

export default {
  targets: [
    {
      name: 'android',
      engine: mobile({ platform: 'android', device: EMULATOR }),
      app: { bundleId: APP_ID },
    },
  ],
  workers: 1,
} satisfies E2EConfig;
