package com.example.core

/** Illustrative focus mapping; not calibrated to GTA V. */
object ModifierDofPreview {
    fun radius(values: Map<String, Float>, distance: Float): Float {
        fun v(tag: String, fallback: Float) = values[tag]?.takeIf { it.isFinite() } ?: fallback
        fun ramp(x: Float, a: Float, b: Float) = ((x-a)/maxOf(b-a, 1f)).coerceIn(0f, 1f)
        val far = v("dof_far", 500f).coerceIn(1f, 10000f)
        val midBlur = v("dof_blur_mid", 0f).coerceIn(0f, 1f)
        val farBlur = v("dof_blur_far", 0f).coerceIn(0f, 1f)
        var amount = midBlur * ramp(distance, 0f, far) + (farBlur-midBlur)*ramp(distance, far, far*2f)
        if (v("dof_enable_hq", 0f) > 0.5f) {
            val nearIn = v("dof_hq_nearplane_in", 0f)
            val nearOut = v("dof_hq_nearplane_out", 0f)
            val farIn = v("dof_hq_farplane_in", far)
            val farOut = v("dof_hq_farplane_out", far*2f)
            val near = 1f-ramp(distance, minOf(nearIn,nearOut), maxOf(nearIn,nearOut))
            val distant = ramp(distance, minOf(farIn,farOut), maxOf(farIn,farOut))
            amount = maxOf(amount, maxOf(near,distant)*v("dof_hq_shallowdof", 0f).coerceIn(0f,1f), v("dof_hq_smallblur",0f).coerceIn(0f,1f))
        }
        return amount.coerceIn(0f,1f)*18f
    }
}
