# engine.shader
OpenGL ES 3.0 dirty-mode surface, RGBA16F intermediate target, linear-light processing, gradient uniforms,
mask texture input and three-tier LRU cache. The host app must upload source and ML Kit subject-mask
textures on the GL thread. GL_R8 brush-mask FBO allocation and ML Kit inference are integration adapters
because device extension support and model lifecycle must be managed by the host.
