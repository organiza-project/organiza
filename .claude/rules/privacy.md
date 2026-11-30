# Privacy rules

- No analytics, crash-reporting or ad SDKs, in any module or build type.
- Logs stay on the device and never contain URLs, window titles or package usage.
- No table feeds sync in plain form. Only two things leave a device, both sealed and padded and
  readable only by the person's linked devices: the usage report of ADR-0028 and the habit and task
  changes of ADR-0042. Never send usage or habits any other way.
- Notes never leave the device unless the person asks the AI about that one note (ADR-0030).
- Calling a hash commitment a "zero-knowledge proof" is not allowed (ADR-0006).
- Keys live in the platform keystore. Never write them to plaintext storage, logs or tests.
