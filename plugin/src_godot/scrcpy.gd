extends AspectRatioContainer
class_name Scrcpy

enum State {
	DISCONNECTED,
	CONNECTING,
	RETRYING_AFTER_ERROR,
	CONNECTED
}

const ACTION_DOWN := 0
const ACTION_UP := 1
const ACTION_MOVE := 2

var _adb_host: String
@export var adb_host: String:
	get:
		return _adb_host
	set(value):
		_adb_host = value
		_check_valid()
@export var adb_port := 5555
@export var auto_connect := false
## Please note that not all video decoders support all sizes.
@export var stream_max_size := 1920
@export var bit_rate := 8000000
@export var max_fps := 0
@export var display_id := 0

signal validity_changed(valid: bool)
signal state_changed(state: State)

var _plugin
var _external_texture: ExternalTexture
var _texture_id: int
var _valid: bool = false
var valid: bool:
	get: return _valid
var _state: State = State.DISCONNECTED
var state: State:
	get: return _state
var _accumulated_time = 0.0
var _color_rect: ColorRect

func _init() -> void:
	size_flags_vertical = Control.SIZE_EXPAND_FILL

func _ready() -> void:
	_external_texture = ExternalTexture.new()
	_plugin = Engine.get_singleton("GodotScrcpy")
	_texture_id = _external_texture.get_external_texture_id()
	
	var shader := GodotScrcpy_Utils.load_relative(get_script(), "scrcpy.gdshader")
	var shader_material := ShaderMaterial.new()
	shader_material.shader = shader
	shader_material.set_shader_parameter("video_tex", _external_texture)
	_color_rect = ColorRect.new()
	_color_rect.material = shader_material	
	
	_color_rect.gui_input.connect(_on_rect_gui_input)
	_color_rect.mouse_filter = Control.MOUSE_FILTER_STOP
	add_child(_color_rect)
	_check_valid()
	if auto_connect:
		connect_scrcpy()

func connect_scrcpy() -> void:
	if not valid:
		push_error("invalid scrcpy configuration")
	_plugin.connect(
		get_instance_id(),
		_texture_id,
		adb_host,
		adb_port,
		stream_max_size,
		bit_rate,
		max_fps,
		display_id
	)

func disconnect_scrcpy() -> void:
	_plugin.disconnect(get_instance_id())

func _update_state(new_state: State) -> void:
	if _state != new_state:
		_state = new_state
		state_changed.emit(_state)

func _check_valid() -> void:
	var was_valid := _valid
	var trimmed_adb_host = adb_host.strip_edges()
	_valid = trimmed_adb_host.length() > 0 and adb_host == trimmed_adb_host
	if _valid != was_valid:
		validity_changed.emit(_valid)

func _on_rect_gui_input(event: InputEvent) -> void:
	if event is InputEventScreenTouch:
		if event.pressed:
			var relative_position = GodotScrcpy_Utils.get_relative_position(_color_rect.size, event.position)
			_plugin.sendTouchEvent(get_instance_id(), ACTION_DOWN, event.index, relative_position.x, relative_position.y)
		else:
			var relative_position = GodotScrcpy_Utils.get_relative_position(_color_rect.size, event.position)
			_plugin.sendTouchEvent(get_instance_id(), ACTION_UP, event.index, relative_position.x, relative_position.y)
		accept_event()
	elif event is InputEventScreenDrag:
		var relative_position = GodotScrcpy_Utils.get_relative_position(_color_rect.size, event.position)
		_plugin.sendTouchEvent(get_instance_id(), ACTION_MOVE, event.index, relative_position.x, relative_position.y)
		accept_event()

func _process(_dt: float) -> void:
	_accumulated_time += _dt
	if _accumulated_time >= 1.0:
		_accumulated_time = 0.0
		if _plugin:
			var v = Vector2(_plugin.getWidth(get_instance_id()), _plugin.getHeight(get_instance_id()))
			if (v.x > 0 and v.y > 0):
				ratio = float(v.x) / float(v.y)
	if _plugin:
		RenderingServer.call_on_render_thread(func(): _plugin.renderTick(get_instance_id()))
		_update_state(_plugin.getState(get_instance_id()))
