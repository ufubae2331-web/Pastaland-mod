--!strict
-- Ajustes generales del juego. Cambiar aquí es la forma más rápida de equilibrar.
local Config = {
	NOMBRE_JUEGO = "¡Pasta Sobre Ruedas!",
	VERSION = "0.5.0",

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

	-- Eventos durante el servicio
	PROB_VIP = 0.08, -- probabilidad de que un cliente sea VIP
	PAGO_VIP = 5,
	DURACION_HORA_PUNTA = 15,

	-- Tutorial: la guía con flechas sale sola hasta completar estos días
	DIAS_TUTORIAL = 2,

	-- Monetización. Con ID 0 no se muestra nada: créalos en el Creator Dashboard y pega aquí sus IDs.
	PASES = {
		dobleMonedas = { id = 0, nombre = "Doble Monedas", emoji = "💰", descripcion = "×2 monedas para siempre" },
		ayudanteVIP = { id = 0, nombre = "Ayudante VIP", emoji = "🤖", descripcion = "+4 platos por minuto del Ayudante" },
		autoDorada = { id = 0, nombre = "Autocaravana Dorada", emoji = "👑", descripcion = "Pintura dorada brillante" },
	},
	PRODUCTOS = {
		monedasPequeno = { id = 0, nombre = "Bolsa de monedas", emoji = "👛", minutos = 10 },
		monedasGrande = { id = 0, nombre = "Cofre de monedas", emoji = "💎", minutos = 60 },
	},
}

return Config
