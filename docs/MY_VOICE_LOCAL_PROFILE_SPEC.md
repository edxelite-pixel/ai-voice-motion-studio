# My Voice — local profile contract v1

Status: design only; no Android UI, model, or runtime dependency is approved.
Date: 2026-12-20

## Purpose
Define a stable, engine-neutral way for Android to store a user's permitted voice reference and, later, an engine-specific adaptation. A reference recording is not a trained model.

## Non-negotiable rules
- Local by default: no network upload, cloud training, analytics event, or remote inference.
- Before capture/import, require explicit confirmation that the user owns the voice or has permission from its owner. No profile can be created without it.
- This acknowledgement is not legal proof and does not replace the selected engine's licence.
- Do not import third-party pretrained weights, voice assets, lexicons, or training data through this profile mechanism.
- Do not promise Hindi and English cloning from one profile until a cleared engine demonstrates it.
- Deletion must remove source audio, transcript, derived embeddings/adapters, temporary files, and metadata. Failed partial deletion must be visible and retryable.
- Export is explicit; no automatic sharing or external-service backup.

## Storage layout
Use app-private internal storage, not the public Music folder:

```text
files/my_voice/
  profiles/
    <profile-id>/
      manifest.json
      source/reference.wav
      derived/<engine-id>/
      tmp/
```

- Profile ID is a random UUID and must not contain personal identity.
- Store a validated mono PCM WAV. Keep an original import only if a future engine requires it; otherwise remove import temporaries.
- Isolate derived artifacts by engine ID/version. Never assume compatibility across engines.
- Do not expose recordings through broad media permissions.

## Manifest format
Version 1 example; values are illustrative:

```json
{
  "schema_version": 1,
  "profile_id": "7f0f7b9e-0a3c-4f7b-9c43-2dbe9c12a101",
  "display_name": "My voice",
  "created_at_utc": "2026-12-20T00:00:00Z",
  "updated_at_utc": "2026-12-20T00:00:00Z",
  "source_audio": {
    "relative_path": "source/reference.wav",
    "sha256": "<sha256>",
    "duration_ms": 0,
    "sample_rate_hz": 24000,
    "channels": 1,
    "encoding": "PCM_S16LE"
  },
  "transcript": {
    "text": "",
    "language_tag": "hi-IN",
    "confirmed_by_user": false
  },
  "permission": {
    "confirmed": false,
    "confirmation_version": 1,
    "confirmed_at_utc": null
  },
  "engine_binding": {
    "engine_id": null,
    "engine_version": null,
    "artifact_relative_path": null,
    "artifact_sha256": null,
    "artifact_kind": null
  },
  "state": "reference_ready"
}
```

## Field constraints
- Reject unknown future schema versions safely; preserve the profile directory for a later app version.
- Profile ID, directory name and manifest ID must match.
- Display name is a label, never a filesystem path.
- Audio paths must be normalized relative paths contained inside the profile directory. Reject absolute paths, traversal, escaping symlinks and missing files.
- Calculate SHA-256 after writing the normalized WAV and verify before engine use.
- Read duration, sample rate, channels and encoding from the validated WAV header; never trust imported metadata.
- Transcript may be empty until the chosen engine requires it. Then show it and require user confirmation.
- Use BCP-47 language tags. Mixed-language metadata is allowed only if the chosen engine supports it.
- Permission confirmation must be true before synthesis. Do not collect identity documents.
- Engine binding stays null until an engine creates a documented local artifact. Store exact engine ID/version and checksum.
- States: imported, quality_checked, reference_ready, adaptation_pending, adapted, error. Transitions must be explicit and recoverable.

## Capture/import validation
1. Decode and reject unsupported/corrupt files.
2. Require intelligible single-speaker speech without music or other voices; obtain transcript if the engine requires it.
3. Measure duration, clipping, silence ratio, peak level, sample rate and channels.
4. Do not invent a universal minimum duration; use the selected engine's documented and tested requirement.
5. Provide playback preview and allow replacement before save.
6. Normalize only to the selected engine's documented input format.

Do not add speaker-ID detection, denoising, ASR or neural quality scoring until each model/dependency and its offline behaviour pass the licence audit.

## Lifecycle and failure handling
- Stage in a temporary directory; validate audio and manifest; atomically move into the profiles directory only when complete.
- Rename updates only display name and timestamp.
- Replace recording by staging and validating a new source, then atomically swapping it; invalidate derived artifacts.
- Adaptation writes into tmp; publish only after checksum/format validation.
- On adaptation failure, retain the valid reference and remove incomplete derived/temp files.
- Delete the complete profile directory and profile-specific cache/index entries. If deletion fails, mark pending deletion, prevent use, and offer retry.
- App uninstall removes app-private profiles under Android's normal app-data lifecycle. Explain that exported copies are outside app control.
- Export only on user request; include only the selected profile and warn that it contains sensitive voice data.

## Engine adapter boundary
The app should depend on a narrow interface, not a specific model:
- validateReference(audio, transcript, requirements)
- prepareProfile(profileDirectory, engineConfig)
- synthesize(text, profileId, languageTag, outputConfig)
- deleteDerivedArtifacts(profileId)

Exact Kotlin types/threading are deferred until an engine is selected. An adapter must declare input duration/format, output languages, peak memory estimate, cancellation behaviour, licence inventory, and whether it performs reference conditioning or actual fine-tuning.

## Acceptance gates before implementation
1. Engine and every shipped code/weight/data/frontend/dependency component pass the MIT/Apache-2.0/BSD and provenance audit.
2. Local profile use works with network disabled.
3. Hindi and English from one profile are demonstrated if advertised.
4. Representative Android ARM64 device passes memory, thermal, latency, quality and cancellation tests.
5. Create/replace/rename/export/delete and interrupted-operation recovery have automated tests.
6. Privacy disclosure distinguishes reference conditioning from a trained/finetuned model.

Until all gates pass, this is a design contract only. Do not add My Voice screens, permissions, storage code, model downloads or dependencies to production app.
