package com.example.core

/**
 * Human-readable meanings for RGB groups shown in the Colors screen.
 *
 * Meanings are technical interpretations of the field names and the archive's
 * parameter groupings, not claims of Rockstar-authored documentation.
 */
internal object ParameterMeaningCatalog {
    private val colorGroups = mapOf(
        "sky_zenith_col" to ("Colour at the sky zenith (the point directly overhead)." to "Warna langit pada titik zenit, yaitu bagian langit tepat di atas pengamat."),
        "sky_zenith_transition_col" to ("Transition colour between the zenith region and the surrounding sky." to "Warna peralihan antara area zenit (langit atas) dan bagian langit di sekitarnya."),
        "sky_azimuth_east_col" to ("Sky colour on the eastern side of the horizon." to "Warna langit pada sisi timur cakrawala."),
        "sky_azimuth_west_col" to ("Sky colour on the western side of the horizon." to "Warna langit pada sisi barat cakrawala."),
        "sky_azimuth_transition_col" to ("Transition colour used between the east- and west-facing sky regions." to "Warna peralihan antara area langit yang menghadap timur dan barat."),
        "sky_horizon_col" to ("Colour of the sky near the horizon line." to "Warna langit di sekitar garis cakrawala."),
        "sky_plane_col" to ("Colour of the distant sky plane behind the main sky dome." to "Warna bidang langit jauh yang berada di belakang kubah langit utama."),
        "sky_sun_col" to ("Base colour assigned to the sun's sky lighting." to "Warna dasar yang digunakan untuk cahaya matahari pada langit."),
        "sky_sun_disc_col" to ("Colour of the visible sun disc." to "Warna piringan matahari yang terlihat."),
        "sky_moon_col" to ("Colour assigned to the moon." to "Warna yang digunakan untuk bulan."),
        "sky_cloud_base_col" to ("Base colour of the main cloud layer." to "Warna dasar lapisan awan utama."),
        "sky_cloud_mid_col" to ("Colour of the middle region of the main cloud layer." to "Warna bagian tengah lapisan awan utama."),
        "sky_cloud_shadow_col" to ("Colour used for shaded areas of the main cloud layer." to "Warna untuk bagian lapisan awan utama yang berada dalam bayangan."),
        "sky_small_cloud_col" to ("Colour of the smaller or filler cloud layer." to "Warna lapisan awan kecil atau awan pengisi."),
        "fog_col" to ("Base colour of distance or atmospheric fog." to "Warna dasar kabut jarak atau kabut atmosfer."),
        "fog_east_col" to ("Fog colour associated with the eastern sky direction." to "Warna kabut yang berkaitan dengan arah langit timur."),
        "fog_haze_col" to ("Colour of the atmospheric haze layer." to "Warna lapisan kabut tipis atmosfer."),
        "fog_moon_col" to ("Fog colour under moonlit conditions." to "Warna kabut pada kondisi pencahayaan bulan."),
        "fog_near_col" to ("Colour of fog in the near-field region." to "Warna kabut pada area yang dekat dengan pengamat."),
        "light_dir_col" to ("Colour of the directional light contribution." to "Warna kontribusi cahaya terarah."),
        "light_directional_amb_col" to ("Colour of directional ambient lighting." to "Warna pencahayaan ambient terarah."),
        "light_natural_amb_up_col" to ("Colour of upward natural ambient lighting." to "Warna pencahayaan ambient alami dari arah atas."),
        "light_natural_amb_down_col" to ("Colour of downward natural ambient lighting." to "Warna pencahayaan ambient alami dari arah bawah."),
        "light_artificial_ext_up_col" to ("Colour of upward-facing exterior artificial lighting." to "Warna pencahayaan buatan eksterior yang mengarah ke atas."),
        "light_artificial_ext_down_col" to ("Colour of downward-facing exterior artificial lighting." to "Warna pencahayaan buatan eksterior yang mengarah ke bawah."),
        "light_artificial_int_up_col" to ("Colour of upward-facing interior artificial lighting." to "Warna pencahayaan buatan interior yang mengarah ke atas."),
        "light_artificial_int_down_col" to ("Colour of downward-facing interior artificial lighting." to "Warna pencahayaan buatan interior yang mengarah ke bawah."),
        "light_ray_col" to ("Colour tint applied to light rays." to "Warna yang diterapkan pada efek berkas cahaya."),
        "ped_light_col" to ("Colour of the dedicated ped or character light." to "Warna cahaya khusus untuk karakter atau ped."),
        "postfx_correct_col" to ("RGB colour tint used by the post-processing colour-correction stage." to "Warna tint RGB yang digunakan pada tahap koreksi warna post-processing."),
        "postfx_grad_top_col" to ("Colour used at the top region of the post-processing colour gradient." to "Warna untuk bagian atas gradien warna post-processing."),
        "postfx_grad_middle_col" to ("Colour used at the middle region of the post-processing colour gradient." to "Warna untuk bagian tengah gradien warna post-processing."),
        "postfx_grad_bottom_col" to ("Colour used at the bottom region of the post-processing colour gradient." to "Warna untuk bagian bawah gradien warna post-processing."),
        "postfx_shift_col" to ("RGB tint used by the post-processing colour-shift effect." to "Warna tint RGB untuk efek pergeseran warna post-processing."),
        "postfx_vignetting_col" to ("Colour tint applied around the image edges by the vignette effect." to "Warna tint pada tepi gambar yang dihasilkan efek vignette."),
        "nv_colorLum" to ("Night-vision colour for the standard luminance range." to "Warna night vision untuk rentang luminansi standar."),
        "nv_colorLowLum" to ("Night-vision colour for low-luminance areas." to "Warna night vision untuk area dengan luminansi rendah."),
        "nv_colorHighLum" to ("Night-vision colour for high-luminance areas." to "Warna night vision untuk area dengan luminansi tinggi."),
        "water_col" to ("Base RGB colour of the water surface." to "Warna RGB dasar permukaan air."),
    )

    fun colorDescription(baseName: String): Pair<String, String>? =
        colorGroups.entries.firstOrNull { it.key.equals(baseName.trim(), ignoreCase = true) }?.value
}
