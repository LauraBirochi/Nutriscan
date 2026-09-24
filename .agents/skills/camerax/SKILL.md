---
name: camerax
description: Provide technical guidance for Android camera development with CameraX. Use when implementing camera features, handling asynchronous recording lifecycles, wiring low-level hardware interop using CameraX, or integrating ML Kit or Media3 effects.
license: Complete terms in LICENSE.txt
metadata:
  author: Google LLC
  last-updated: '2026-08-14'
  keywords:
  - recipe
  - Android
  - Camera
  - Camera1
  - Camera2
  - CameraX
  - migration
  - Compose
  - guide
  - dependencies
  - PreviewView
  - CameraXViewfinder
  - ImageCapture
  - VideoCapture
  - ImageAnalysis
---

This skill provides procedural guidance and standard patterns for building camera applications on Android, with a focus on CameraX, including its `Camera2Interop` utilities, and Media3 integrations.

## Core workflows

### Handling immutable API patterns

Various Android camera and media APIs, especially CameraX `VideoCapture`, use a **fluent, immutable builder-like pattern** where methods return a new instance. Failing to reassign these results in settings, such as audio, being ignored.

**Pattern: Reassignment is required**

```kotlin
// WRONG
run {
  val pending = recorder.prepareRecording(context, opts)
  pending.withAudioEnabled() // This returns a new instance which is ignored
  val active = pending.start(exec, listener)
}

// CORRECT
run {
  val pending = recorder.prepareRecording(context, opts)
      .withAudioEnabled() // Chaining works
  val active = pending.start(exec, listener)
}

// ALSO CORRECT
run {
  var pending = recorder.prepareRecording(context, opts)
  pending = pending.withAudioEnabled() // Reassignment
  val active = pending.start(exec, listener)
}
```

### Migrating to CameraX

When migrating legacy camera codebases to the CameraX Jetpack library:
- **Camera1 to CameraX**: Migrate legacy `android.hardware.Camera` implementations, surface handling, and manual lifecycles to CameraX `ProcessCameraProvider` and `PreviewView`.
- **Camera2 to CameraX**: Migrate `android.hardware.camera2` implementations, session state callbacks, and interop patterns using `Camera2Interop`.

### Comprehensive feature blueprinting

For multi-step camera features, follow structured design patterns:
- **Manual controls**: Break down into ViewModel state, controller layer, and `Camera2Interop` session configurations.
- **RAW capture**: Separate JPEG and RAW output configurations into discrete build steps.
- **Custom effects**: Prefer `Media3Effect` or `SurfaceProcessor` over manual OpenGL pipelines unless absolute performance is required.
- **Low-light**: Leverage Night Mode extensions and low-light boost APIs.
- **Foldables**: Account for dynamic display orientation, postures, and hinge state changes.
- **Thermals and power**: Manage `StreamUseCase` optimizations and respond to thermal state updates.
- **Testing and fakes**: Use `FakeCameraConfig`, handle asynchronous lifecycles, and validate analysis pipelines.
- **ML Kit spatial analysis**: Handle coordinate mapping, rotation logic, and mirrored lens handling when integrating ML Kit detectors with CameraX `ImageAnalysis`.

### API discovery

Always use higher-level abstractions instead of low-level manual wiring:
- **Analysis**: Use `MlKitAnalyzer` or `ImageAnalysis.Analyzer` with target resolution and backpressure strategy.
- **Filters and effects**: Use `Media3Effect` for standard post-processing.
- **Multi-camera**: Use `ConcurrentCamera` APIs for dual-stream setups.

### Code quality and architectural rules

Adhere to the following Android ecosystem standard patterns when building your camera implementations:
- **Testing, fakes over mocks**: Avoid mocking libraries like `Mockito`, especially for multi-step CameraX interfaces like `ImageProxy`. Build "Fakes" to verify state rather than implementation details.
- **Google Truth assertions**: Use `assertThat` over standard `JUnit` assertions like `assertEquals` for improved readability.
- **Explicit test runners**: Always define an explicit `@RunWith` for test classes to ensure the CI environment executes them correctly.
- **Semantic UI merging**: When building custom camera controls in Compose, such as a button with an `Icon` and `Text`, use `semantics { mergeDescendants = true }` to ensure screen readers announce them as a single, coherent unit.

## Low-light features (Night mode & Low Light Boost)

This section covers implementing low-light features using **Night mode extensions** and **Low Light Boost (LLB)**.

### Choosing the right tool

| Feature | Used for | Implementation | UX impact |
|---|---|---|---|
| **Night mode** | High-quality stills | `ExtensionsManager` | Possibly requires user to hold still for several seconds. |
| **LLB, AE mode** | Real-time preview or video | `Camera2Interop`, CameraX utility | Hardware drops the frame rate to increase brightness. |
| **LLB, Play services** | Real-time preview and video | `SurfaceProcessor` | Software-based brightening; maintains a higher frame rate. |

### Night mode extension

CameraX Extensions provide access to the device's built-in computational photography pipeline.

#### Basic setup

To set up the extension, initialize the extension manager:

```kotlin
// Use ListenableFuture.await() extension function for coroutine support
val extensionsManager = ExtensionsManager.getInstanceAsync(context, cameraProvider).await()
if (extensionsManager.isExtensionAvailable(cameraSelector, ExtensionMode.NIGHT)) {
    val nightSelector = extensionsManager.getExtensionEnabledCameraSelector(
        cameraSelector, ExtensionMode.NIGHT
    )
    cameraProvider.bindToLifecycle(lifecycleOwner, nightSelector, imageCapture, preview)
}
```

#### Comprehensive features

- **Image postview**: Display a low-resolution image immediately while the multi-frame processing occurs.

  ```kotlin
  val imageCapture = ImageCapture.Builder()
      .setPostviewEnabled(true)
      .build()
  ```
- **Extension strength**: Let users control the intensity of the night effect.

  ```kotlin
  val extensionsManager = ExtensionsManager.getInstanceAsync(context, cameraProvider).await()
  val extensionsControl = extensionsManager.getCameraExtensionsControl(camera.cameraControl)
  extensionsControl?.setExtensionStrength(strength)
  ```
- **Capture progress**: Show a UI progress bar for long exposures.

  ```kotlin
  try {
      val result = imageCapture.takePicture(outputOptions)
      // Use result.savedUri or other fields
  } catch (e: ImageCaptureException) {
      // Handle capture failure
  }
  ```

### Low-light boost (LLB)

LLB is designed for preview and video streams where you prefer high frame rates.

#### AE mode

The built-in CameraX way to prioritize brightness. It modifies the hardware's auto-exposure algorithm.

- **Activation**: Use `CameraControl.enableLowLightBoostAsync`.
- **Implementation**:

  ```kotlin
  // Enable Low Light Boost (LLB) natively in CameraX 1.4+
  camera.cameraControl.enableLowLightBoostAsync(true)
  ```
- **Monitoring**: Observe `CameraInfo.lowLightBoostState` to track when the hardware actively applies the enhancement.

#### Google Play services LLB

It's a multi-step implementation that uses a session-based `SurfaceProcessor`.

**Dependency**: `com.google.android.gms:play-services-camera-low-light-boost`

To implement Google Play services LLB, follow these core steps:

1. **Initialize client**: `val client = LowLightBoost.getClient`.
2. **Implement `SurfaceProcessor`**:
   - **Manage session**: Call `client.createSession`.
   - **Forward required metadata**: Observe the camera's `TotalCaptureResult` stream and forward every result to the session: `session.processCaptureResult`.
   - **Provide surface**: Get the input surface from the session, `session.getCameraSurface`, and provide it to the camera's `SurfaceRequest`.
   - **Lifecycle**: Release the session, `session.release`, when the processor is closed or the `SurfaceRequest` completes.
3. **Wire using `CameraEffect`**:

   ```kotlin
   val effect = SimpleCameraEffect(
       CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE,
       executor,
       llbSurfaceProcessor
   ) { throw it }

   // Add to UseCaseGroup
   val useCaseGroup = UseCaseGroup.Builder()
       .addUseCase(preview)
       .addUseCase(videoCapture)
       .addEffect(effect)
       .build()
   ```
4. **Scene detection**: Use `session.setSceneDetectorCallback` to receive `boostStrength` updates for real-time UI indicators.

#### Low-light implementation notes

- **Thread safety**: Always handle `ExtensionsManager` and `LowLightBoostClient` initialization asynchronously.
- **FPS trade-offs**: AE mode LLB often drops the frame rate significantly to increase brightness.
- **Compatibility**: Extensions, Night Mode, possibly conflict with `ConcurrentCamera`. Always verify support before binding.

## Hardware and device diversity

Camera apps run on a wide variety of hardware, from mobile phones and foldables to tablets and laptops. Have consideration for the specific hardware the app is running on.
- **Form factors**: Account for screen size and orientation changes on foldables and tablets.
- **Multi-camera arrays**: Support switching between rear-facing and front-facing cameras or multi-lens setups.
- **Feature parity**: Check hardware capabilities (flash, auto-focus, zoom) before enabling them.

## Common pitfalls

- **Asynchronous lifecycles**: Check `isRecording` state before attempting to stop or pause. Handle `VideoRecordEvent.Start` for UI state updates, not just the initial call.
- **Thread safety**: Camera callbacks often run on background executors. Dispatch UI updates on the main thread.
- **Permission handling**: Check `CAMERA` permission; check for `RECORD_AUDIO` specifically when enabling audio in `VideoCapture`.

