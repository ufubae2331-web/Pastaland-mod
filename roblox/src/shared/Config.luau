--!strict
-- Ajustes generales del juego. Cambiar aquí es la forma más rápida de equilibrar.
local Config = {
	NOMBRE_JUEGO = "¡Pasta Sobre Ruedas!",
	VERSION = "0.2.0",

	MAX_JUGADORES_SALA = 4,

	-- Guardado
	DATASTORE = "PastaSobreRuedas_v1",
	AUTOGUARDADO = 120,

	-- Mundo: cada partida se construye lejos del lobby, en su propia franja.
	ORIGEN_PARTIDAS = Vector3.new(4000, 0, 0),
	ESPACIO_PARTIDAS = 1200,

	-- Viaje
	LARGO_TRAMO = 650, -- studs de carretera entre pueblo y pueblo
	ANCHO_CARRETERA = 44,
	VELOCIDAD_BASE = 42,
	MONEDAS_CAMINO = 14,
	OBSTACULOS_CAMINO = 10,

	-- Servicio
	DURACION_SERVICIO = 100,
	TIEMPO_COCCION = 7,
	PACIENCIA_BASE = 38,
	INTERVALO_CLIENTES = 8,
	PUESTOS_COLA = 4,

	-- Resumen
	ESPERA_RESUMEN = 60, -- si el anfitrión no elige, se sigue solo

	-- Renacer estelar
	RENACER_MINIMO = 25000,
	BONO_ESTRELLA = 0.10,
}

return Config
