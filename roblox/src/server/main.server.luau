-- Punto de entrada del servidor.
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Remotos = require(Shared.Remotos) -- crea los remotos antes que nada
local Config = require(Shared.Config)

local Datos = require(script.Parent.Datos)
local Economia = require(script.Parent.Economia)
local Monetizacion = require(script.Parent.Monetizacion)
local Insignias = require(script.Parent.Insignias)
local Recompensas = require(script.Parent.Recompensas)
local Misiones = require(script.Parent.Misiones)
local Personaje = require(script.Parent.Personaje)
local Clasificacion = require(script.Parent.Clasificacion)
local Partida = require(script.Parent.Partida)
local Salas = require(script.Parent.Salas)
local Lobby = require(script.Parent.Mundo.Lobby)

Lobby.iluminar()
Lobby.construir()

-- Primero los módulos que escuchan "Datos.Cargado"; luego empieza la carga de jugadores.
Monetizacion.iniciar()
Insignias.iniciar()
Recompensas.iniciar()
Misiones.iniciar()
Personaje.iniciar()
Datos.iniciar()
Clasificacion.iniciar()
Partida.iniciar()
Salas.iniciar()

Remotos.funcion("Comprar").OnServerInvoke = function(jugador, tipo, id)
	return Economia.comprar(jugador, tipo, id)
end

print(`[Servidor] {Config.NOMBRE_JUEGO} v{Config.VERSION} listo`)
