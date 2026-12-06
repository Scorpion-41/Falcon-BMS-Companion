package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.data.mission.Live
import com.bmscompanion.app.data.mission.MfdKey
import com.bmscompanion.app.data.mission.NavPoint
import com.bmscompanion.app.data.mission.Pilot
import com.bmscompanion.app.data.mission.RwrContact
import com.bmscompanion.app.data.mission.Voice
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.BaseTSD
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinNT
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

// Falcon BMS shared memory (<BMS>\Tools\SharedMem\FlightData.h; BMS 4.38.2: FlightData v118, FlightData2 v24, StringData v5).
//
// UPDATING FOR A NEW BMS VERSION: diff the new FlightData.h against the field lists below. BMS only appends fields at the
// end, so usually nothing changes here; add new trailing fields in header order and types. See docs/UPDATING.md.

/** Computes C struct offsets with MSVC default alignment (the structs only hold 1-, 2- and 4-byte types). */
private class StructLayout {
    var size = 0
        private set
    private fun field(bytes: Int, count: Int = 1): Int {
        size = (size + bytes - 1) / bytes * bytes
        return size.also { size += bytes * count }
    }
    fun f(count: Int = 1) = field(4, count)    // float
    fun i(count: Int = 1) = field(4, count)    // int / unsigned long
    fun s(count: Int = 1) = field(2, count)    // short / unsigned short
    fun b(count: Int = 1) = field(1, count)    // char / unsigned char
    val totalSize get() = (size + 3) / 4 * 4
}

/** FlightData field offsets (header order). */
private object FD {
    private val l = StructLayout()
    val x = l.f(); val y = l.f(); val z = l.f(); val xDot = l.f(); val yDot = l.f(); val zDot = l.f()
    val alpha = l.f(); val beta = l.f(); val gamma = l.f(); val pitch = l.f(); val roll = l.f(); val yaw = l.f()
    val mach = l.f(); val kias = l.f(); val vt = l.f(); val gs = l.f(); val windOffset = l.f(); val nozzlePos = l.f()
    val internalFuel = l.f(); val externalFuel = l.f(); val fuelFlow = l.f(); val rpm = l.f(); val ftit = l.f(); val gearPos = l.f(); val speedBrake = l.f(); val epuFuel = l.f(); val oilPressure = l.f()
    val lightBits = l.i()
    val headPitch = l.f(); val headRoll = l.f(); val headYaw = l.f()
    val lightBits2 = l.i(); val lightBits3 = l.i()
    val chaffCount = l.f(); val flareCount = l.f()
    val noseGearPos = l.f(); val leftGearPos = l.f(); val rightGearPos = l.f()
    val adiIlsHorPos = l.f(); val adiIlsVerPos = l.f()
    val courseState = l.i(); val headingState = l.i(); val totalStates = l.i()
    val courseDeviation = l.f(); val desiredCourse = l.f(); val distanceToBeacon = l.f(); val bearingToBeacon = l.f(); val currentHeading = l.f(); val desiredHeading = l.f()
    val deviationLimit = l.f(); val halfDeviationLimit = l.f(); val localizerCourse = l.f(); val airbaseX = l.f(); val airbaseY = l.f(); val totalValues = l.f()
    val trimPitch = l.f(); val trimRoll = l.f(); val trimYaw = l.f()
    val hsiBits = l.i()
    val dedLines = l.b(5 * 26); val invert = l.b(5 * 26); val pflLines = l.b(5 * 26); val pflInvert = l.b(5 * 26)
    val ufcTChan = l.i(); val auxTChan = l.i()
    val rwrObjectCount = l.i()
    val rwrSymbol = l.i(40); val bearing = l.f(40); val missileActivity = l.i(40); val missileLaunch = l.i(40); val selected = l.i(40); val lethality = l.f(40); val newDetection = l.i(40)
    val fwd = l.f(); val aft = l.f(); val total = l.f()
    val versionNum = l.i()
    val headX = l.f(); val headY = l.f(); val headZ = l.f()
    val mainPower = l.i()
    val size = l.totalSize
}

/** FlightData2 field offsets (header order). */
internal object FD2 {
    private val l = StructLayout()
    val nozzlePos2 = l.f(); val rpm2 = l.f(); val ftit2 = l.f(); val oilPressure2 = l.f()
    val navMode = l.b()
    val aauz = l.f()
    val tacanInfo = l.b(2)
    val altCalReading = l.i()
    val altBits = l.i(); val powerBits = l.i(); val blinkBits = l.i()
    val cmdsMode = l.i()
    val uhfPanelPreset = l.i(); val uhfPanelFrequency = l.i()
    val cabinAlt = l.f(); val hydPressureA = l.f(); val hydPressureB = l.f()
    val currentTime = l.i()
    val vehicleACD = l.s()
    val versionNum = l.i()
    val fuelFlow2 = l.f()
    val rwrInfo = l.b(512)
    val lefPos = l.f(); val tefPos = l.f(); val vtolPos = l.f()
    val pilotsOnline = l.b()
    val pilotsCallsign = l.b(32 * 12)
    val pilotsStatus = l.b(32)
    val bumpIntensity = l.f()
    val latitude = l.f(); val longitude = l.f()
    val rttSize = l.s(2); val rttArea = l.s(7 * 4)
    val iffBackupMode1Digit1 = l.b(); val iffBackupMode1Digit2 = l.b(); val iffBackupMode3ADigit1 = l.b(); val iffBackupMode3ADigit2 = l.b()
    val instrLight = l.b()
    val bettyBits = l.i(); val miscBits = l.i()
    val ralt = l.f(); val bingoFuel = l.f(); val caraAlow = l.f(); val bullseyeX = l.f(); val bullseyeY = l.f()
    val bmsVersionMajor = l.i(); val bmsVersionMinor = l.i(); val bmsVersionMicro = l.i(); val bmsBuildNumber = l.i()
    val stringAreaSize = l.i(); val stringAreaTime = l.i(); val drawingAreaSize = l.i()
    val turnRate = l.f()
    val floodConsole = l.b()
    val magDeviationSystem = l.f(); val magDeviationReal = l.f()
    val ecmBits = l.i(5)
    val ecmOper = l.b()
    val rwrJammingStatus = l.b(40)
    val radio2Preset = l.i(); val radio2Frequency = l.i()
    val iffTransponderActiveCode1 = l.b()
    val iffTransponderActiveCode2 = l.s(); val iffTransponderActiveCode3A = l.s(); val iffTransponderActiveCodeC = l.s(); val iffTransponderActiveCode4 = l.s()
    val tacanIlsFrequency = l.i()
    val desiredRttFps = l.i()
    val sideSlipdeg = l.f(); val gsMax = l.f(); val gsMin = l.f()
    // version 24 (4.38.2): the sun's position in the sky, radians (azimuth 0..2pi, elevation -pi/2..pi/2)
    val sunAzimuth = l.f(); val sunElevation = l.f()
    val size = l.totalSize
}

/**
 * The MFD button legends BMS publishes (`OSBData` in FlightData.h, area "FalconSharedOsbMemoryArea").
 *
 * This is the **bezel**, not the display. BMS puts nothing about what the MFD is drawing into shared memory — no
 * radar video, no targeting picture, no HSD symbology — but it does publish all 20 option-select-button legends of
 * each MFD, two lines of up to seven characters each, and which of them the sim has boxed. That is enough to say
 * which page each MFD is on and what every button would do, which is what a pilot glancing at a kneeboard wants.
 *
 * `OsbLabel` is `char line1[8]; char line2[8]; bool inverted;` — all of alignment 1, so 17 bytes with no padding,
 * and `OSBData` is `leftMFD[20]` followed by `rightMFD[20]`.
 */
object Osb {
    const val AREA = "FalconSharedOsbMemoryArea"
    const val STRING_LEN = 8
    const val LABEL_BYTES = STRING_LEN * 2 + 1
    const val BUTTONS = 20
    const val SIZE = LABEL_BYTES * BUTTONS * 2
}

/** StringData identifiers (enum StringIdentifier in FlightData.h), verified against a running BMS 4.38.1 with --dumpstrings. */
object StringId {
    /** Where the ACMI recordings go (`User\Acmi` unless the install says otherwise). */
    const val BmsAcmiDirectory = 7
    const val BmsBriefingsDirectory = 8
    const val BmsPictureDirectory = 12
    const val ThrName = 13
    const val AcName = 29
    const val NavPoint = 33
    const val VoiceHelpers = 35
    private val names = listOf(
        "BmsExe", "KeyFile", "BmsBasedir", "BmsBinDirectory", "BmsDataDirectory", "BmsUIArtDirectory", "BmsUserDirectory", "BmsAcmiDirectory",
        "BmsBriefingsDirectory", "BmsConfigDirectory", "BmsLogsDirectory", "BmsPatchDirectory", "BmsPictureDirectory", "ThrName", "ThrCampaigndir",
        "ThrTerraindir", "ThrArtdir", "ThrMoviedir", "ThrUisounddir", "ThrObjectdir", "Thr3ddatadir", "ThrMisctexdir", "ThrSounddir", "ThrTacrefdir",
        "ThrSplashdir", "ThrCockpitdir", "ThrSimdatadir", "ThrSubtitlesdir", "ThrTacrefpicsdir", "AcName", "AcNCTR", "ButtonsFile", "CockpitFile",
        "NavPoint", "ThrTerrdatadir", "VoiceHelpers",
    )
    fun name(id: Int) = names.getOrNull(id) ?: "id$id"
}

/** Everything read from BMS shared memory at one moment. */
class BmsSnapshot {
    var available = false
    var flying = false
    var live = Live()
    val strings = HashMap<Int, String>()
    val navPointStrings = ArrayList<String>()
    var version: String? = null
    var hsiBits = 0L
    var lightBits = 0L
    var pilotsOnline = 0
    val pilotStatus = ArrayList<Int>()
}

/** Reads the BMS shared memory areas. Opens them fresh on every read so a closed BMS never leaves stale data. */
object SharedMemoryReader {
    private const val FT_PER_NM = 6076.12
    private const val HSI_FLYING = 0x80000000L
    const val FLIGHT_DATA = "FalconSharedMemoryArea"
    const val FLIGHT_DATA2 = "FalconSharedMemoryArea2"
    const val STRINGS = "FalconSharedMemoryAreaString"

    val structSizes get() = FD.size to FD2.size

    fun read(): BmsSnapshot {
        val snap = BmsSnapshot()
        if (!BmsInstall.isBmsRunning()) return snap
        val fd = map(FLIGHT_DATA, FD.size) ?: return snap
        val fd2 = map(FLIGHT_DATA2, FD2.size)
        snap.available = true
        val hsi = fd.u32(FD.hsiBits)
        snap.flying = hsi and HSI_FLYING != 0L
        snap.hsiBits = hsi
        snap.lightBits = fd.u32(FD.lightBits)
        // BMS 4.38.1 does not set the documented hsiBits Flying flag; the pilot status table (3 = FLYING) is reliable.
        if (!snap.flying && fd2 != null && (fd.f(FD.x) != 0f || fd.f(FD.y) != 0f)) {
            val pilots = fd2.u8(FD2.pilotsOnline).coerceIn(0, 32)
            if ((0 until pilots).any { fd2.u8(FD2.pilotsStatus + it) == 3 }) snap.flying = true
        }
        if (fd2 != null && fd2.i(FD2.bmsVersionMajor) > 0)
            snap.version = "${fd2.i(FD2.bmsVersionMajor)}.${fd2.i(FD2.bmsVersionMinor)}.${fd2.i(FD2.bmsVersionMicro)} (${fd2.i(FD2.bmsBuildNumber)})"

        readStrings(fd2?.u32(FD2.stringAreaSize) ?: 0L, snap)

        val rwr = (0 until fd.i(FD.rwrObjectCount).coerceIn(0, 40)).map { k ->
            RwrContact(
                sym = fd.i(FD.rwrSymbol + 4 * k),
                brg = norm360(fd.f(FD.bearing + 4 * k) * 180.0 / PI),
                lethality = fd.f(FD.lethality + 4 * k).toDouble(),
                launch = fd.i(FD.missileLaunch + 4 * k) != 0,
                lock = fd.i(FD.missileActivity + 4 * k) != 0,
                selected = fd.i(FD.selected + 4 * k) != 0,
                new = fd.i(FD.newDetection + 4 * k) != 0,
            )
        }
        val xDot = fd.f(FD.xDot).toDouble()
        val yDot = fd.f(FD.yDot).toDouble()
        // which key file BMS has loaded depends on the aircraft (the F-15's twin)
        BmsKeys.aircraft = snap.strings[StringId.AcName]
        var live = Live(
            t = System.currentTimeMillis(),
            flying = snap.flying,
            theater = snap.strings[StringId.ThrName],
            aircraft = snap.strings[StringId.AcName],
            x = fd.f(FD.x).toDouble(), y = fd.f(FD.y).toDouble(), altFt = -fd.f(FD.z).toDouble(),
            hdgTrue = norm360(fd.f(FD.yaw) * 180.0 / PI),
            hdgMag = norm360(fd.f(FD.currentHeading).toDouble()),
            kias = fd.f(FD.kias).toDouble(), mach = fd.f(FD.mach).toDouble(),
            gsKts = sqrt(xDot * xDot + yDot * yDot) * 3600 / FT_PER_NM,
            vviFpm = -fd.f(FD.zDot) * 60.0,
            gLoad = fd.f(FD.gs).toDouble(), aoa = fd.f(FD.alpha).toDouble(),
            fuelInternal = fd.f(FD.internalFuel).toDouble(), fuelExternal = fd.f(FD.externalFuel).toDouble(), fuelFlow = fd.f(FD.fuelFlow).toDouble(),
            // the cockpit's totalizer (the TOTAL of the fuel gauge and the DED's BINGO page), when it reads as one
            fuelTotalizer = totalizer(fd.f(FD.total).toDouble(), fd.f(FD.internalFuel).toDouble() + fd.f(FD.externalFuel).toDouble()),
            chaff = max(0f, fd.f(FD.chaffCount)).toInt(), flares = max(0f, fd.f(FD.flareCount)).toInt(),
            gear = fd.f(FD.gearPos).toDouble(), speedBrake = fd.f(FD.speedBrake).toDouble(),
            desiredCourse = fd.f(FD.desiredCourse).toDouble(),
            beaconBrg = fd.f(FD.bearingToBeacon).toDouble(), beaconNm = fd.f(FD.distanceToBeacon).toDouble(),
            ded = (0 until 5).map { dedString(fd, FD.dedLines + it * 26, 26) },
            dedInvert = invertLines(fd, FD.invert),
            pfl = (0 until 5).map { dedString(fd, FD.pflLines + it * 26, 26) }.takeIf { it.any { s -> s.isNotBlank() } } ?: emptyList(),
            pflInvert = invertLines(fd, FD.pflInvert),
            rwr = rwr,
        )
        if (fd2 != null) {
            val online = fd2.u8(FD2.pilotsOnline).coerceIn(0, 32)
            snap.pilotsOnline = online
            for (k in 0 until max(online, 1)) snap.pilotStatus += fd2.u8(FD2.pilotsStatus + k)
            val ufcBits = fd2.u8(FD2.tacanInfo)
            val auxBits = fd2.u8(FD2.tacanInfo + 1)
            val ufc = fd.i(FD.ufcTChan)
            val aux = fd.i(FD.auxTChan)
            val bullX = fd2.f(FD2.bullseyeX)
            val bullY = fd2.f(FD2.bullseyeY)
            live = live.copy(
                radarAltFt = fd2.f(FD2.ralt).toDouble(),
                bingo = fd2.f(FD2.bingoFuel).toDouble(),
                magDev = fd2.f(FD2.magDeviationSystem).toDouble().takeIf { it.isFinite() && kotlin.math.abs(it) <= 60.0 },
                // FlightData2 version 24 (4.38.2). An older BMS's area is shorter and the copy zero-pads it, so the
                // figures are believed only from an area that says version 24 or later.
                sunAzDeg = if (fd2.i(FD2.versionNum) >= 24) sunDeg(fd2.f(FD2.sunAzimuth), 0.0, 2 * PI)?.let(::norm360) else null,
                sunElDeg = if (fd2.i(FD2.versionNum) >= 24) sunDeg(fd2.f(FD2.sunElevation), -PI / 2, PI / 2) else null,
                timeSec = fd2.i(FD2.currentTime),
                lat = fd2.f(FD2.latitude).toDouble(), lon = fd2.f(FD2.longitude).toDouble(),
                navMode = fd2.u8(FD2.navMode),
                ilsFreq = fd2.i(FD2.tacanIlsFrequency),
                uhfPreset = fd2.i(FD2.uhfPanelPreset), uhfFreq = fd2.i(FD2.uhfPanelFrequency),
                bullX = if (bullX != 0f || bullY != 0f) bullX.toDouble() else null,
                bullY = if (bullX != 0f || bullY != 0f) bullY.toDouble() else null,
                // Two TACAN sources: UFC (DED T-ILS page, usually the home base from the DTC) and the AUX COMM panel.
                tacanUfc = tacanLabel(ufc, ufcBits),
                tacanAux = tacanLabel(aux, auxBits),
                tacan = preferredTacan(ufc, ufcBits, aux, auxBits),
                pilots = (0 until online).mapNotNull { k ->
                    latin1(fd2, FD2.pilotsCallsign + k * 12, 12).takeIf { it.isNotEmpty() }?.let { Pilot(it, fd2.u8(FD2.pilotsStatus + k)) }
                },
            )
        }
        val nav = snap.navPointStrings.mapNotNull(::parseNavPoint)
        // Back in BMS's 2D screens the string area keeps the last 3D flight's voice helpers (its departure, arrival,
        // alternate, tanker and AWACS) while its steerpoints are gone: they are served only while they are this jet's,
        // in 3D, so a new mission's pages never take the last one's bases from them (voiceIsCurrent).
        if (voiceIsCurrent(snap.flying, nav)) snap.strings[StringId.VoiceHelpers]?.let { live = live.copy(voice = parseVoice(it)) }
        // The MFD bezels are their own area and an older BMS may not publish them at all, so a missing one simply
        // leaves both lists empty and the page says what it is missing.
        readOsb()?.let { (l, r) -> live = live.copy(mfdLeft = l, mfdRight = r) }
        snap.live = live.copy(navPoints = nav)
        return snap
    }

    /**
     * FlightData's `total` (the fuel totalizer) when it reads as the jet's fuel: not 0, finite, and within a third of
     * internal + external ([sum]; the two can differ by what the totalizer counts, never by a factor). Else 0, and
     * the devices add internal and external as before.
     */
    /** A sun angle in radians as degrees, or null when it is not a number or outside [lo]..[hi] (with a little slack). */
    internal fun sunDeg(rad: Float, lo: Double, hi: Double): Double? =
        rad.toDouble().takeIf { it.isFinite() && it >= lo - 0.01 && it <= hi + 0.01 }?.let { it * 180.0 / PI }

    internal fun totalizer(total: Double, sum: Double): Double = when {
        !total.isFinite() || total <= 0.0 -> 0.0
        sum <= 0.0 -> if (total < 100_000.0) total else 0.0
        total in sum * 0.75..sum * 1.33 -> total
        else -> 0.0
    }

    /** The two MFD bezels, left then right, or null when BMS is not publishing them. See [Osb]. */
    private fun readOsb(): Pair<List<MfdKey>, List<MfdKey>>? {
        val b = map(Osb.AREA, Osb.SIZE) ?: return null
        fun key(i: Int): MfdKey {
            val at = i * Osb.LABEL_BYTES
            return MfdKey(
                a = latin1(b, at, Osb.STRING_LEN),
                b = latin1(b, at + Osb.STRING_LEN, Osb.STRING_LEN),
                inverted = b.u8(at + Osb.STRING_LEN * 2) != 0,
            )
        }
        val left = (0 until Osb.BUTTONS).map { key(it) }
        val right = (0 until Osb.BUTTONS).map { key(Osb.BUTTONS + it) }
        // An area that exists but has never been written is 680 zero bytes: that is "no legends", not "all blank".
        return if (left.all { it.blank } && right.all { it.blank }) null else left to right
    }

    /** [map], for the other readers in this package (the RTT textures need FlightData2's layout fields). */
    internal fun mapArea(name: String, size: Int): ByteBuffer? = map(name, size)

    /** Copies a named shared memory area (at most [size] bytes; shorter areas of older BMS versions are zero-padded). */
    private fun map(name: String, size: Int): ByteBuffer? {
        val k = Kernel32.INSTANCE
        val handle = k.OpenFileMapping(WinNT.FILE_MAP_READ, false, name) ?: return null
        try {
            val view = k.MapViewOfFile(handle, WinNT.FILE_MAP_READ, 0, 0, 0) ?: return null
            try {
                val available = regionSize(view)
                val bytes = view.getByteArray(0, min(size.toLong(), available).toInt())
                return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).put(bytes).also { it.rewind() }
            } finally {
                k.UnmapViewOfFile(view)
            }
        } catch (_: Throwable) {
            return null
        } finally {
            k.CloseHandle(handle)
        }
    }

    private fun regionSize(p: Pointer): Long {
        val info = WinNT.MEMORY_BASIC_INFORMATION()
        Kernel32.INSTANCE.VirtualQueryEx(Kernel32.INSTANCE.GetCurrentProcess(), p, info, BaseTSD.SIZE_T(info.size().toLong()))
        return info.regionSize.toLong()
    }

    private fun readStrings(areaSize: Long, snap: BmsSnapshot) {
        val k = Kernel32.INSTANCE
        val handle = k.OpenFileMapping(WinNT.FILE_MAP_READ, false, STRINGS) ?: return
        try {
            val view = k.MapViewOfFile(handle, WinNT.FILE_MAP_READ, 0, 0, 0) ?: return
            try {
                var cap = regionSize(view)
                if (areaSize > 0) cap = min(cap, areaSize)
                if (cap < 12) return
                val count = view.getInt(4).toLong() and 0xFFFFFFFFL
                var off = 12L
                var n = 0L
                while (n < count && off + 8 <= cap) {
                    val id = view.getInt(off)
                    val len = view.getInt(off + 4).toLong() and 0xFFFFFFFFL
                    off += 8
                    if (off + len + 1 > cap) break
                    val str = String(view.getByteArray(off, len.toInt()), Charsets.ISO_8859_1)
                    off += len + 1
                    if (id == StringId.NavPoint) snap.navPointStrings += str else snap.strings[id] = str
                    n++
                }
            } finally {
                k.UnmapViewOfFile(view)
            }
        } catch (_: Throwable) {
            // area not present
        } finally {
            k.CloseHandle(handle)
        }
    }

    /**
     * NP:<index>,<type>,<x>,<y>,<z>,<grnd_elev>;[O1:..;][O2:..;][PT:"name",range,declutter;]
     *
     * Every type is kept as BMS names it: `WP` steerpoints, `PT` pre-planned threats, `L1`-`L4` the points of lines 1-4,
     * `CB` the campaign bullseye, and the others. A steerpoint's offset aimpoints (`O1`/`O2`: bearing, range, elevation)
     * go into [NavPoint.oa1Brg] … [NavPoint.oa2ElevFt] as BMS sends them (FlightData.h gives no units; the cartridge's
     * `[NAV OFFSETS]` has true degrees and feet). A PPT's range is in feet like the cartridge's; one under
     * [DtcParser.MARKER_FT] is a marker (AWACS, tanker: `Ppt.ini` gives them 0.1 ft) and gets [NavPoint.rangeNm] 0, not a
     * ring of 0.1 nm.
     */
    fun parseNavPoint(s: String): NavPoint? {
        var np: NavPoint? = null
        for (part in s.split(';').filter { it.isNotEmpty() }) {
            val colon = part.indexOf(':')
            if (colon < 0) continue
            val tag = part.substring(0, colon).trim()
            val fields = part.substring(colon + 1).split(',')
            if (tag == "NP" && fields.size >= 5) {
                // FlightData.h says "10s of feet" but BMS 4.38.1 sends feet (matches the DTC .ini values exactly)
                np = NavPoint(i = num(fields[0]).toInt(), type = fields[1].trim(), x = num(fields[2]), y = num(fields[3]), altFt = abs(num(fields[4])))
            } else if (tag == "PT" && np != null && fields.size >= 2) {
                val r = num(fields[1])
                np = np.copy(name = fields[0].trim().trim('"'), rangeNm = if (r < DtcParser.MARKER_FT) 0.0 else r / FT_PER_NM)
            } else if ((tag == "O1" || tag == "O2") && np != null && fields.size >= 3) {
                val brg = num(fields[0])
                val rng = num(fields[1])
                val elev = num(fields[2])
                np = if (tag == "O1") np.copy(oa1Brg = brg, oa1RngFt = rng, oa1ElevFt = elev) else np.copy(oa2Brg = brg, oa2RngFt = rng, oa2ElevFt = elev)
            }
        }
        return np
    }

    /** Whether the voice helpers are the jet's own: it flies, or it has route steerpoints (it is in 3D). */
    internal fun voiceIsCurrent(flying: Boolean, nav: List<com.bmscompanion.app.data.mission.NavPoint>): Boolean =
        flying || nav.any { it.type == "WP" && (it.x != 0.0 || it.y != 0.0) }

    fun parseVoice(s: String): Voice {
        val parts = s.split(',')
        val ps = parts.getOrNull(0)?.split('|').orEmpty()
        fun tok(i: Int) = parts.getOrNull(i)?.trim()?.takeUnless { it.equals("None", ignoreCase = true) }
        return Voice(
            flight = ps.getOrNull(0)?.trim(), seats = ps.getOrNull(1)?.trim(),
            tanker = tok(1), awacs = tok(2), departure = tok(3), arrival = tok(4), alternate = tok(5),
        )
    }

    /** "75X", "12Y A/A". tacanInfo bits: 0x01 = X band, 0x02 = air-to-air mode. */
    fun tacanLabel(channel: Int, bits: Int): String? =
        if (channel > 0) "$channel${if (bits and 1 != 0) "X" else "Y"}${if (bits and 2 != 0) " A/A" else ""}" else null

    /**
     * The channel to show as the aircraft's TACAN. An air-to-air or Y-band channel is one the pilot tuned
     * (tanker, wingman), while an X-band T/R channel is normally an airbase, so the A/A or Y source wins.
     */
    fun preferredTacan(ufcChannel: Int, ufcBits: Int, auxChannel: Int, auxBits: Int): String? {
        fun rank(ch: Int, bits: Int) = when { ch <= 0 -> 0; bits and 2 != 0 -> 3; bits and 1 == 0 -> 2; else -> 1 }
        val u = rank(ufcChannel, ufcBits)
        val a = rank(auxChannel, auxBits)
        if (u == 0 && a == 0) return null
        return if (a > u) tacanLabel(auxChannel, auxBits) else tacanLabel(ufcChannel, ufcBits)
    }

    // a value that is not a finite number is 0: NaN or infinity could not be carried in the JSON answer
    private fun num(s: String) = s.trim().toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    private fun norm360(d: Double): Double { val r = d % 360; return if (r < 0) r + 360 else r }

    /** DED uses special glyphs: 0x01 = selection box/asterisk, 0x02 = degree sign. */
    private fun dedString(b: ByteBuffer, off: Int, max: Int): String = buildString {
        for (k in 0 until max) {
            val c = b.get(off + k).toInt() and 0xFF
            if (c == 0) break
            append(when { c == 1 -> '*'; c == 2 -> '°'; c < 32 -> ' '; else -> c.toChar() })
        }
    }

    /**
     * The DED's (or PFL's) `Invert[5][26]` lines as five strings of the same cells as the text, `#` where BMS draws the
     * cell highlighted (inverse video), a space elsewhere, trailing spaces dropped. A cell counts as inverted when its
     * invert byte is neither 0 nor a space (BMS writes 2 there; some tools copy the character itself). Empty when no
     * cell is inverted, so a plain DED costs nothing on the wire.
     */
    internal fun invertLines(b: ByteBuffer, off: Int): List<String> {
        val lines = (0 until 5).map { row ->
            buildString { for (k in 0 until 25) { val c = b.get(off + row * 26 + k).toInt() and 0xFF; append(if (c != 0 && c != 32) '#' else ' ') } }.trimEnd()
        }
        return if (lines.all { it.isEmpty() }) emptyList() else lines
    }

    private fun latin1(b: ByteBuffer, off: Int, max: Int): String {
        var len = 0
        while (len < max && b.get(off + len).toInt() != 0) len++
        return String(ByteArray(len) { b.get(off + it) }, Charsets.ISO_8859_1).trim()
    }

    private fun ByteBuffer.f(off: Int) = getFloat(off)
    private fun ByteBuffer.i(off: Int) = getInt(off)
    private fun ByteBuffer.u32(off: Int) = getInt(off).toLong() and 0xFFFFFFFFL
    private fun ByteBuffer.u8(off: Int) = get(off).toInt() and 0xFF
}
