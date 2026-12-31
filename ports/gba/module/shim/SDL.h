// The engine's mobile_platform.cpp asks SDL for the storage folder. The module has no SDL and sets its own folder.
#pragma once
static inline const char *SDL_AndroidGetInternalStoragePath(void) { return nullptr; }
