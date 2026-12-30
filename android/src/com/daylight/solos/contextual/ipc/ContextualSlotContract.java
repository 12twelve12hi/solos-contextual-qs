package com.daylight.solos.contextual.ipc;

import android.net.Uri;

/**
 * Public IPC contract for Sol:OS Contextual Quick Settings.
 * Enables BOTH the standalone DC1 overlay shade AND future native AOSP SystemUI Quick Settings
 * to query slots, toggle shims, adjust live parameters, swap slots, and synthesize/refine AI shims
 * via ContentResolver.call() and ContentObserver notifications with zero AOSP fork coupling.
 */
public final class ContextualSlotContract {

    private ContextualSlotContract() {}

    public static final String AUTHORITY = "com.daylight.solos.contextual.provider";
    public static final String PERMISSION_ACCESS_CONTEXTUAL_SLOTS =
            "com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS";

    public static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY);
    public static final Uri URI_ACTIVE_APP = Uri.withAppendedPath(CONTENT_URI, "active_app");
    public static final Uri URI_SLOTS = Uri.withAppendedPath(CONTENT_URI, "slots");
    public static final Uri URI_ACTIVE_SHIMS = Uri.withAppendedPath(CONTENT_URI, "active_shims");
    public static final Uri URI_CATALOG = Uri.withAppendedPath(CONTENT_URI, "catalog");
    public static final Uri URI_MEMORY_VAULT = Uri.withAppendedPath(CONTENT_URI, "memory_vault");
    public static final Uri URI_PRIVACY_MODE = Uri.withAppendedPath(CONTENT_URI, "privacy_mode");

    // ContentProvider.call() method names
    public static final String METHOD_GET_ACTIVE_SLOTS = "GET_ACTIVE_SLOTS";
    public static final String METHOD_TOGGLE_SHIM = "TOGGLE_SHIM";
    public static final String METHOD_UPDATE_SHIM_PARAM = "UPDATE_SHIM_PARAM";
    public static final String METHOD_SWAP_SLOT = "SWAP_SLOT";
    public static final String METHOD_SYNTHESIZE_AI_SHIM = "SYNTHESIZE_AI_SHIM";
    public static final String METHOD_REFINE_AI_SHIM = "REFINE_AI_SHIM";
    public static final String METHOD_LIST_CATALOG = "LIST_CATALOG";
    public static final String METHOD_SET_SIMULATED_APP = "SET_SIMULATED_APP";
    public static final String METHOD_GET_ACTIVE_SHIMS = "GET_ACTIVE_SHIMS";
    public static final String METHOD_RESET_APP = "RESET_APP";
    public static final String METHOD_EXPORT_BUNDLE = "EXPORT_BUNDLE";
    public static final String METHOD_IMPORT_BUNDLE = "IMPORT_BUNDLE";

    // Wave 3 Universal App I/O Pillar IPC methods
    public static final String METHOD_RUN_CROSS_APP_PIPE = "RUN_CROSS_APP_PIPE";
    public static final String METHOD_EVAL_VIEW_TRANSFORM = "EVAL_VIEW_TRANSFORM";
    public static final String METHOD_RUN_MICRO_APPLET = "RUN_MICRO_APPLET";
    public static final String METHOD_QUERY_MEMORY_VAULT = "QUERY_MEMORY_VAULT";

    // V3 Astra Council Narrow Capability Broker IPC methods
    public static final String METHOD_SET_PRIVACY_MODE = "SET_PRIVACY_MODE";
    public static final String METHOD_GET_PRIVACY_MODE = "GET_PRIVACY_MODE";
    public static final String METHOD_RESOLVE_DOC_ANCHOR = "RESOLVE_DOC_ANCHOR";

    // Request Bundle extras
    public static final String EXTRA_PACKAGE = "package";
    public static final String EXTRA_SLOT_ID = "slot_id";
    public static final String EXTRA_SLOT_INDEX = "slot_index";
    public static final String EXTRA_SLOT_JSON = "slot_json";
    public static final String EXTRA_BASE_SLOT_JSON = "base_slot_json";
    public static final String EXTRA_LOCKED_PARAMS = "locked_params";
    public static final String EXTRA_DRY_RUN = "dry_run";
    public static final String EXTRA_ACTIVE = "active";
    public static final String EXTRA_PARAM_KEY = "param_key";
    public static final String EXTRA_PARAM_VALUE = "param_value";
    public static final String EXTRA_PARAM_TYPE = "param_type";
    public static final String EXTRA_PROMPT = "prompt";
    public static final String EXTRA_BIND_SLOT_INDEX = "bind_slot_index";
    public static final String EXTRA_BUNDLE_JSON = "bundle_json";

    // Wave 3 Universal App I/O Request extras
    public static final String EXTRA_PIPE_ID = "pipe_id";
    public static final String EXTRA_PIPE_SPEC_JSON = "pipe_spec_json";
    public static final String EXTRA_PAYLOAD_JSON = "payload_json";
    public static final String EXTRA_LENS_KIND = "lens_kind";
    public static final String EXTRA_SCREEN_SNAPSHOT_JSON = "screen_snapshot_json";
    public static final String EXTRA_BOUNDS_JSON = "bounds_json";
    public static final String EXTRA_APPLET_ID = "applet_id";
    public static final String EXTRA_APPLET_SPEC_JSON = "applet_spec_json";
    public static final String EXTRA_APPLET_ACTION = "applet_action";
    public static final String EXTRA_MEMORY_QUERY = "memory_query";
    public static final String EXTRA_MEMORY_ENTRY_JSON = "memory_entry_json";
    public static final String EXTRA_MEMORY_OP = "memory_op";
    public static final String EXTRA_VOICE_TRANSCRIPT = "voice_transcript";
    public static final String EXTRA_USER_CONFIRMED = "user_confirmed";

    // V3 Astra Council Request extras
    public static final String EXTRA_PRIVACY_MODE = "privacy_mode";
    public static final String EXTRA_DOC_ANCHOR_URI = "doc_anchor_uri";
    public static final String EXTRA_STAGED_ARTIFACT_JSON = "staged_artifact_json";
    public static final String EXTRA_ARTIFACT_ID = "artifact_id";
    public static final String EXTRA_STAGE_ID = "stage_id";
    public static final String EXTRA_STAGED_PAYLOAD_JSON = "staged_payload_json";

    // Response Bundle keys
    public static final String RESULT_OK = "ok";
    public static final String RESULT_ERROR = "error";
    public static final String RESULT_ACTIVE_APP_JSON = "active_app_json";
    public static final String RESULT_PROFILE_JSON = "profile_json";
    public static final String RESULT_SLOTS_JSON = "slots_json";
    public static final String RESULT_SLOT_JSON = "slot_json";
    public static final String RESULT_SOLSHIM_V1_JSON = "solshim_v1_json";
    public static final String RESULT_SOLSHIM_V2_JSON = "solshim_v2_json";
    public static final String RESULT_VERIFICATION_JSON = "verification_json";
    public static final String RESULT_LIVE_CONTROLS_JSON = "live_controls_json";
    public static final String RESULT_DIFF_SUMMARY = "diff_summary";
    public static final String RESULT_ACTIVE_SHIMS_JSON = "active_shims_json";
    public static final String RESULT_CATALOG_JSON = "catalog_json";
    public static final String RESULT_PINNED_APPS_JSON = "pinned_apps_json";
    public static final String RESULT_SYSTEM_SETTINGS_JSON = "system_settings_json";
    public static final String RESULT_IS_ACTIVE = "is_active";
    public static final String RESULT_BUNDLE_JSON = "bundle_json";

    // Wave 3 Universal App I/O Response keys
    public static final String RESULT_PIPE_RESULT_JSON = "pipe_result_json";
    public static final String RESULT_VIEW_TRANSFORM_JSON = "view_transform_json";
    public static final String RESULT_APPLET_STATE_JSON = "applet_state_json";
    public static final String RESULT_MEMORY_JSON = "memory_json";
    public static final String RESULT_TAINT_DECISION_JSON = "taint_decision_json";

    // V3 Astra Council Response keys
    public static final String RESULT_PRIVACY_MODE_JSON = "privacy_mode_json";
    public static final String RESULT_DOC_ANCHOR_JSON = "doc_anchor_json";
    public static final String RESULT_RECEIPT_JSON = "receipt_json";
    public static final String RESULT_OP_STATUS = "op_status";

    // Explicit async operation statuses (replacing silent { ok: true, is_active: false })
    public static final String OP_STATUS_COMPLETED = "completed";
    public static final String OP_STATUS_QUEUED_ASYNC = "queued_async";
    public static final String OP_STATUS_TIMED_OUT = "timed_out";

    // Broadcast Intent actions
    public static final String ACTION_ACTIVE_APP_CHANGED =
            "com.daylight.solos.contextual.ACTION_ACTIVE_APP_CHANGED";
    public static final String ACTION_SLOTS_UPDATED =
            "com.daylight.solos.contextual.ACTION_SLOTS_UPDATED";
    public static final String ACTION_SHIM_STATE_CHANGED =
            "com.daylight.solos.contextual.ACTION_SHIM_STATE_CHANGED";

    public static Uri slotsUriForPackage(String packageName) {
        return packageName == null || packageName.isEmpty()
                ? URI_SLOTS
                : Uri.withAppendedPath(URI_SLOTS, packageName);
    }
}
