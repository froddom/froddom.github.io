package com.example.froddom.ui

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

/**
 * Session 109: Android's gamepad events made into [PadState]s for [onPad]. Android reports a DualSense's buttons as keys, its D-pad as keys or as the hat axes and its triggers as axes,
 * mostly as keys too: whichever says a button is down counts.
 */
class AndroidPad(private val onPad: (PadState) -> Unit) {
  private var keys = 0
  private var axes = 0
  /** Session 111: the touchpad's click, which Android reports as a mouse's or a touchpad's button. */
  private var click = 0
  private var sticks = PadState.NEUTRAL

  private fun send() = onPad(sticks.copy(buttons = keys or axes or click))

  /** True if it was a pad's: it goes no further, or Android would make a Back of the Circle. */
  fun key(e: KeyEvent): Boolean {
    if (!KeyEvent.isGamepadButton(e.keyCode) && PAD_SOURCES.none(e::isFromSource)) return false
    if (e.action == KeyEvent.ACTION_MULTIPLE) return false
    return key(e.keyCode, e.action == KeyEvent.ACTION_DOWN)
  }

  internal fun key(code: Int, down: Boolean): Boolean {
    val button = button(code) ?: return false
    keys = if (down) keys or button.bit else keys and button.bit.inv()
    send()
    return true
  }

  fun motion(e: MotionEvent): Boolean {
    if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.action != MotionEvent.ACTION_MOVE) return false
    motion(e::getAxisValue)
    return true
  }

  /**
   * Session 111: true if [e] is a finger or a click on a pad's own touchpad: it is no tap on the screen. A click is the pad's [PadButton.TOUCHPAD]. Moving the pointer about (hovering) stays Android's.
   * A laptop's trackpad or a mouse, which is no part of a gamepad, goes on clicking.
   */
  fun touch(e: MotionEvent): Boolean {
    if (!pointer(e.source) || !ofPad(e.device)) return false
    return click(e.actionMasked, e.buttonState)
  }

  internal fun click(action: Int, buttons: Int): Boolean {
    when (action) {
      MotionEvent.ACTION_DOWN, MotionEvent.ACTION_BUTTON_PRESS -> if (buttons and (MotionEvent.BUTTON_PRIMARY or MotionEvent.BUTTON_SECONDARY) != 0) click = PadButton.TOUCHPAD.bit
      MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_BUTTON_RELEASE -> click = 0
      MotionEvent.ACTION_MOVE, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> return true
      else -> return false
    }
    send()
    return true
  }

  internal fun motion(axis: (Int) -> Float) {
    var held = 0
    fun hold(b: PadButton, on: Boolean) { if (on) held = held or b.bit }
    val hatX = axis(MotionEvent.AXIS_HAT_X)
    val hatY = axis(MotionEvent.AXIS_HAT_Y)
    hold(PadButton.LEFT, hatX < -0.5f); hold(PadButton.RIGHT, hatX > 0.5f); hold(PadButton.UP, hatY < -0.5f); hold(PadButton.DOWN, hatY > 0.5f)
    hold(PadButton.L2, maxOf(axis(MotionEvent.AXIS_LTRIGGER), axis(MotionEvent.AXIS_BRAKE)) > Pad.TRIGGER)
    hold(PadButton.R2, maxOf(axis(MotionEvent.AXIS_RTRIGGER), axis(MotionEvent.AXIS_GAS)) > Pad.TRIGGER)
    axes = held
    sticks = Pad.state(0, axis(MotionEvent.AXIS_X), axis(MotionEvent.AXIS_Y), axis(MotionEvent.AXIS_Z), axis(MotionEvent.AXIS_RZ))
    send()
  }

  /** The pad has gone, or another window has it: its releases will never come. */
  fun letGo() {
    keys = 0; axes = 0; click = 0; sticks = PadState.NEUTRAL
    send()
  }

  companion object {
    private val PAD_SOURCES = listOf(InputDevice.SOURCE_GAMEPAD, InputDevice.SOURCE_JOYSTICK)

    private fun has(sources: Int, source: Int) = sources and source == source

    internal fun pointer(source: Int): Boolean = (has(source, InputDevice.SOURCE_TOUCHPAD) || has(source, InputDevice.SOURCE_MOUSE)) && !has(source, InputDevice.SOURCE_TOUCHSCREEN)

    /** Is [d] a gamepad, or the touchpad of one? Android lists a DualSense's touchpad within the pad or beside it, with the same maker's and product's numbers. */
    private fun ofPad(d: InputDevice?): Boolean = d != null && (has(d.sources, InputDevice.SOURCE_GAMEPAD) || d.vendorId != 0 && InputDevice.getDeviceIds().any { id ->
      InputDevice.getDevice(id)?.let { it.vendorId == d.vendorId && it.productId == d.productId && has(it.sources, InputDevice.SOURCE_GAMEPAD) } == true
    })

    internal fun button(code: Int): PadButton? = when (code) {
      KeyEvent.KEYCODE_BUTTON_A -> PadButton.CROSS
      KeyEvent.KEYCODE_BUTTON_B -> PadButton.CIRCLE
      KeyEvent.KEYCODE_BUTTON_X -> PadButton.SQUARE
      KeyEvent.KEYCODE_BUTTON_Y -> PadButton.TRIANGLE
      KeyEvent.KEYCODE_BUTTON_L1 -> PadButton.L1
      KeyEvent.KEYCODE_BUTTON_R1 -> PadButton.R1
      KeyEvent.KEYCODE_BUTTON_L2 -> PadButton.L2
      KeyEvent.KEYCODE_BUTTON_R2 -> PadButton.R2
      KeyEvent.KEYCODE_BUTTON_THUMBL -> PadButton.L3
      KeyEvent.KEYCODE_BUTTON_THUMBR -> PadButton.R3
      KeyEvent.KEYCODE_BUTTON_SELECT -> PadButton.CREATE
      KeyEvent.KEYCODE_BUTTON_START -> PadButton.OPTIONS
      KeyEvent.KEYCODE_BUTTON_1, KeyEvent.KEYCODE_BUTTON_16 -> PadButton.TOUCHPAD
      KeyEvent.KEYCODE_DPAD_UP -> PadButton.UP
      KeyEvent.KEYCODE_DPAD_DOWN -> PadButton.DOWN
      KeyEvent.KEYCODE_DPAD_LEFT -> PadButton.LEFT
      KeyEvent.KEYCODE_DPAD_RIGHT -> PadButton.RIGHT
      else -> null
    }
  }
}
