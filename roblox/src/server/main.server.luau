-- Punto de entrada del servidor.
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
require(Shared.Remotos) -- crea los remotos antes que nada
local Config = require(Shared.Config)
local Remotos = require(Shared.Remotos)

local Datos = require(script.Parent.Datos)
local Economia = require(script.Parent.Economia)
local Partida = require(script.Parent.Partida)
local Salas = require(script.Parent.Salas)
local Lobby = require(script.Parent.Mundo.Lobby)

Lobby.iluminar()
Lobby.construir()
Datos.iniciar()
Partida.iniciar()
Salas.iniciar()

Remotos.funcion("Comprar").OnServerInvoke = function(jugador, tipo, id)
	return Economia.comprar(jugador, tipo, id)
end

print(`[Servidor] {Config.NOMBRE_JUEGO} v{Config.VERSION} listo`)
