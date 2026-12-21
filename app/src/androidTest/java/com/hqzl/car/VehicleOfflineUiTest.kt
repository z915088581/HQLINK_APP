package com.hqzl.car

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.hqzl.car.VehicleRefresh.Section
import com.hqzl.car.VehicleRefresh.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class VehicleOfflineUiTest {
    @get:Rule val compose = createComposeRule()

    @Before fun requireOfflineEmulatorWithoutAccount() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        check(Build.FINGERPRINT.startsWith("generic") || Build.PRODUCT.startsWith("sdk")) {
            "Run only on a disposable emulator"
        }
        check(Settings.Global.getInt(app.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1 &&
            Settings.Global.getInt(app.contentResolver, Settings.Global.WIFI_ON, -1) == 0) {
            "Take the disposable emulator offline before testing"
        }
        check(app.getSharedPreferences("hq", Context.MODE_PRIVATE).getString("token", "").isNullOrEmpty()) {
            "No logged-in account is allowed during this test"
        }
    }

    @Test fun parsedVehicleStateDrivesRealArchiveWithoutAccountOrTransport() {
        val view = mutableStateOf(VehicleReadView())
        val retry = mutableStateOf<(() -> Unit)?>(null)
        val repository = VehicleRepository { view.value = it }
        val ownerA = Any()
        val ownerB = Any()
        val vehicleA = "SYNTHETIC00000001"
        val vehicleB = "SYNTHETIC00000002"

        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                VehicleSyncNotice(view.value.notice, retry.value)
                ArchiveBody(rows = view.value.archiveRows(false), guestPreview = false)
            }
        }
        fun profile(plate: String, vin: String) = """
            {"data":{"vehicleInfoVO":[{"vehicleInfo":{"seriesName":"不应显示的未识别车辆"}},
            {"vehicleInfo":{"brandName":"测试","seriesName":"车型","vin":"$vin"},
            "vehAccRelVo":{"vehicleNumber":"$plate"}}]}}
        """.trimIndent()
        fun telemetry(km: Int) = """{"result":{"mapData":{"V015":{"val":$km}},"onlineTime":1700000000000}}"""
        fun missingSections(batch: VehicleRefresh.Batch, except: Set<Section>) {
            for (section in Section.entries.filterNot { it in except }) repository.receive(batch, section, false, "")
        }

        lateinit var a: VehicleRefresh.Batch
        lateinit var oldLocation: VehicleResponseParser.Location
        compose.runOnIdle {
            a = checkNotNull(repository.begin(ownerA, false))
            check(repository.chooseVehicle(a, vehicleA))
            val malformedAndValid = listOf("{}", """{"startTime":1}""",
                """{"startTime":9999,"travelOdograph":3}""") +
                (1..5).map { """{"startTime":$it,"travelOdograph":0}""" }
            val parsed = checkNotNull(VehicleResponseParser.parseDriveList(
                """{"result":[${malformedAndValid.joinToString()}]}"""))
            assertEquals(listOf(1L, 2L, 3L, 4L), recentTripPlaces(parsed, 100).map { it.trip.startTime }.toList())
            repository.receive(a, Section.TRIPS, true, """{"result":[]}""")
            assertEquals(emptyList<HqTrip>(), repository.view.data.trips)
            assertEquals(Status.LOADING, view.value.status)
            repository.receive(a, Section.PROFILE, true, profile("合成甲", vehicleA))
            repository.receive(a, Section.SNAPSHOT, true, telemetry(0))
            oldLocation = checkNotNull(repository.receive(a, Section.LOCATION, true,
                """{"location":{"latitude":31.0,"longitude":121.0,"address":"旧车合成地址"}}""")?.location)
            assertEquals("旧车合成地址", oldLocation.addr)
            missingSections(a, setOf(Section.TRIPS, Section.PROFILE, Section.SNAPSHOT, Section.LOCATION))
        }
        compose.onNodeWithText("合成甲").assertIsDisplayed()
        compose.onNodeWithText("0 km").assertIsDisplayed()

        compose.runOnIdle {
            val failed = checkNotNull(repository.begin(ownerA, true))
            check(repository.chooseVehicle(failed, vehicleA))
            missingSections(failed, emptySet())
            assertEquals(Status.FAILED, view.value.status)
        }
        compose.onNodeWithText("刷新失败，显示上次车辆数据").assertIsDisplayed()
        compose.onNodeWithText("合成甲").assertIsDisplayed()

        lateinit var b: VehicleRefresh.Batch
        compose.runOnIdle {
            repository.scopeChanged(null)
            assertNull(view.value.data.profile)
            assertNull(view.value.data.location)
            b = checkNotNull(repository.begin(ownerB, false))
            check(repository.chooseVehicle(b, vehicleB))
            assertNull(repository.receive(a, Section.PROFILE, true, profile("旧请求", vehicleA)))
            repository.address(a, oldLocation, """{"data":{"province":"旧请求地址"}}""")
            assertNull(view.value.data.address)
            repository.receive(b, Section.PROFILE, true, profile("合成乙", vehicleB))
            // A well-formed error response must not update even if it contains old-looking data.
            repository.receive(b, Section.SNAPSHOT, false, telemetry(9876))
            repository.timeout(b)
        }
        compose.onNodeWithText("合成甲").assertDoesNotExist()
        compose.onNodeWithText("旧请求").assertDoesNotExist()
        compose.onNodeWithText("0 km").assertDoesNotExist()
        compose.onNodeWithText("合成乙").assertIsDisplayed()
        compose.onNodeWithText("部分车辆数据未同步").assertIsDisplayed()

        compose.runOnIdle {
            retry.value = {
                val recovery = checkNotNull(repository.begin(ownerB, true))
                check(repository.chooseVehicle(recovery, vehicleB))
                repository.receive(recovery, Section.PROFILE, true, profile("合成乙", vehicleB))
                repository.receive(recovery, Section.SNAPSHOT, true, telemetry(42))
                repository.receive(recovery, Section.LOCATION, true,
                    """{"location":{"latitude":31.0,"longitude":121.0,"address":"合成地址"}}""")
                repository.receive(recovery, Section.STATS, true, """{"data":{"activeDays":0}}""")
                repository.receive(recovery, Section.HISTORY, true, """{"result":{"score":0}}""")
                repository.receive(recovery, Section.WEEK, true, """{"result":[{"travelOdograph":0}]}""")
                repository.receive(recovery, Section.TRIPS, true, """{"result":[]}""")
                assertEquals(Status.CURRENT, view.value.status)
                assertEquals(0, view.value.data.stats?.activeDays)
                assertEquals(0, view.value.data.week?.weekKm)
                assertNull(view.value.notice)
            }
        }
        compose.onNodeWithText("重试同步").performClick()
        compose.onNodeWithText("42 km").assertIsDisplayed()
        compose.onNodeWithText("部分车辆数据未同步").assertDoesNotExist()
    }

    @Test fun safeSubpageRestoresThroughProductionNavigation() {
        val restore = StateRestorationTester(compose)
        restore.setContent { HqApp() }
        compose.onNodeWithText("服务").performClick()
        compose.onNodeWithText("保养计划").performClick()
        compose.onNodeWithText("4,300").assertIsDisplayed()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("4,300").assertIsDisplayed()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.onNodeWithText("保养计划").assertIsDisplayed()
        compose.onNodeWithText("4,300").assertDoesNotExist()
    }
}
