// :platform = Android implementations of :core sources (location, BLE, service, notifications, device).
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.ridecomp.platform"
}

// ShippedRegionIndexTest reads the region indexes the app ships.
tasks.withType<Test>().configureEach {
    inputs.dir(rootProject.file("app/src/main/assets")).withPathSensitivity(PathSensitivity.RELATIVE)
    // SiteEventsTest and SiteCitiesTest read what is made for the site; a folder comes with the first event or city.
    inputs.files(rootProject.fileTree("site/events")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files(rootProject.fileTree("site/cities")).withPathSensitivity(PathSensitivity.RELATIVE)
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.play.services.auth)

    testImplementation(testFixtures(project(":core")))
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
}
