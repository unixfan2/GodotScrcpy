shader_type canvas_item;
render_mode unshaded;

uniform samplerExternalOES video_tex;

void fragment() {
	COLOR = texture(video_tex, UV);
}
