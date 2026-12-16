package com.rainclass.pro.core.model

/**
 * Extensible plugin slot for optional course-level features (e.g. Assignments/Exam
 * viewer in Phase 2, or an optional Brush module if reintroduced later).
 *
 * Keeping this contract in :core:model guarantees that M1 stays lightweight and
 * strictly excludes brushing while leaving a clean drop-in seam for future modules.
 */
interface CourseFeaturePlugin {
    val id: String
    val title: String
    val subtitle: String
    val enabledByDefault: Boolean
}

data class ExtensionSlotDescriptor(
    val id: String,
    val title: String,
    val status: String,
    val description: String,
)
