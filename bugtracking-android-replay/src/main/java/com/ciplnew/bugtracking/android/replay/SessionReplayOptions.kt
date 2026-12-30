package com.ciplnew.bugtracking.android.replay

import com.ciplnew.bugtracking.BugTrackReplayOptions

// since we don't have getters for maskAllText and maskAllimages, they won't be accessible as
// properties in Kotlin, therefore we create these extensions where a getter is dummy, but a setter
// delegates to the corresponding method in BugTrackReplayOptions

/**
 * Mask all text content. Draws a rectangle of text bounds with text color on top. By default only
 * views extending TextView are masked.
 *
 * <p>Default is enabled.
 */
public var BugTrackReplayOptions.maskAllText: Boolean
  @Deprecated("Getter is unsupported.", level = DeprecationLevel.ERROR)
  get() = error("Getter not supported")
  set(value) = setMaskAllText(value)

/**
 * Mask all image content. Draws a rectangle of image bounds with image's dominant color on top. By
 * default only views extending ImageView with BitmapDrawable or custom Drawable type are masked.
 * ColorDrawable, InsetDrawable, VectorDrawable are all considered non-PII, as they come from the
 * apk.
 *
 * <p>Default is enabled.
 */
public var BugTrackReplayOptions.maskAllImages: Boolean
  @Deprecated("Getter is unsupported.", level = DeprecationLevel.ERROR)
  get() = error("Getter not supported")
  set(value) = setMaskAllImages(value)
