# URCLAIM EXECUTOR

An Android-first project targeting **32-bit ARMv7** devices.

## Script file format

Scripts use the `.urclaim.script` extension and this structure:

```text
(My Script)

Code:
print("Hello from URCLAIM!")

////urclaim.script////
```

### Format rules

- The first line in parentheses is the script name.
- `Code:` begins the Lua source.
- `////urclaim.script////` marks the end of the script.
- The app should validate the wrapper and Lua syntax before running.
- Save and reopen scripts without changing their source.

## Planned app features

- Red-and-black Android interface.
- Right-side expandable navigation tab.
- Script editor with a custom coding keyboard.
- Execute and Stop for scripts in the app's **standalone Lua sandbox**.
- Script Search and My Scripts library.
- Open Roblox button, which launches the installed Roblox app when available.

## Safety and compatibility

The Lua runtime is separate from Roblox. This project does not inject code into Roblox, modify its client, or bypass Roblox protections. Game-specific features such as flight should be implemented in a Roblox experience the developer owns, using supported Roblox Studio scripting APIs.

Target: Android 14, ARMv7 / 32-bit. Actual device compatibility and APK builds must be tested before a release is called ready.
