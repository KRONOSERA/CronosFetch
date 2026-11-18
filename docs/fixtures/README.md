# Owned engine test fixture

`EngineSmokeTest` generates a two-second test pattern and sine wave using the
packaged FFmpeg. No third-party media is embedded. Fixture output is dedicated
to CC0 1.0: https://creativecommons.org/publicdomain/zero/1.0/ .

The on-device test serves its generated video at
`http://127.0.0.1:8765/owned.mp4` and a two-item playlist at
`http://127.0.0.1:8765/playlist`. It tests the native engine directly, including
audio extraction. Production source validation rejects HTTP and loopback;
these tests provide no production URL exception or access-control bypass.
They do not establish that live platform extractors or the full HTTPS UI flow work.
