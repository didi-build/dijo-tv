package app.dijo.tv.system.tv

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager

/** What selecting an input tile did. */
enum class InputSwitch {
    /** Asked the TV to show that HDMI input. */
    SWITCHED,

    /** Switching directly was not possible, so the TV's own input picker is open instead. */
    PICKER_OPENED,

    /** Neither worked: Home stays on screen. */
    FAILED,
}

/** Switching to an HDMI input (ARCHITECTURE.md 11, Spike 004). An interface so screens are tested with fakes. */
interface TvInputs {
    /** Switches the TV to HDMI [port], or opens the TV's input picker when it can't. */
    fun switchTo(port: Int): InputSwitch
}

/**
 * The TV's inputs through [TvInputManager]. Finds the input for a port by its label ("HDMI 3") and
 * opens it with the passthrough channel intent. When that is not possible, or [tryDirect] is off
 * because Spike 004 showed the TV ignores it, it opens the TV's input picker: Sony's, else the
 * generic Android TV one, whichever this TV has.
 */
class TvInputManagerInputs(private val context: Context, private val tryDirect: Boolean = true) : TvInputs {
    override fun switchTo(port: Int): InputSwitch {
        if (tryDirect) {
            val id = HdmiInputs.find(port, candidates())
            if (id != null && start(Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(id)))) {
                return InputSwitch.SWITCHED
            }
        }
        val picker = PICKER_ACTIONS.map(::Intent).firstOrNull { it.resolveActivity(context.packageManager) != null }
        return if (picker != null && start(picker)) InputSwitch.PICKER_OPENED else InputSwitch.FAILED
    }

    /** Every input the TV reports. Sony's HDMI ports report a label such as "HDMI 3". */
    private fun candidates(): List<InputCandidate> {
        val manager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager ?: return emptyList()
        return manager.tvInputList.map { info ->
            InputCandidate(
                id = info.id,
                label = info.loadLabel(context)?.toString().orEmpty(),
                isHdmi = info.type == TvInputInfo.TYPE_HDMI,
                parentId = info.parentId,
            )
        }
    }

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }

    private companion object {
        /**
         * Input pickers, most specific first. Neither is documented: developers report Sony's action
         * and the generic Android TV one; only one this TV resolves is ever started.
         */
        val PICKER_ACTIONS = listOf(
            "com.sony.dtv.tvx.inputselect.intent.action.SHOW",
            "com.android.tv.action.VIEW_INPUTS",
        )
    }
}

/** One input as [TvInputManager] reports it, reduced to what matching needs. */
data class InputCandidate(val id: String, val label: String, val isHdmi: Boolean, val parentId: String?)

/** Which reported input is HDMI port N. Pure, so it is tested without a TV. */
object HdmiInputs {
    private val PORT_IN_LABEL = Regex("""\bHDMI\s*(\d+)\b""", RegexOption.IGNORE_CASE)

    /**
     * The id of the HDMI port itself (not a device behind it, which has a parent) whose label names
     * [port], such as "HDMI 3" or "HDMI 3/ARC". Null when no label says so: then the picker opens
     * rather than a guess switching to the wrong device.
     */
    fun find(port: Int, inputs: List<InputCandidate>): String? = inputs
        .filter { it.isHdmi && it.parentId == null }
        .firstOrNull { PORT_IN_LABEL.find(it.label)?.groupValues?.get(1)?.toIntOrNull() == port }
        ?.id
}
