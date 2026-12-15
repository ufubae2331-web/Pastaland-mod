--!strict
-- Punto de entrada del servidor.
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Config = require(ReplicatedStorage.Shared.Config)

print(`[Servidor] {Config.NOMBRE_JUEGO} v{Config.VERSION} iniciado`)

Players.PlayerAdded:Connect(function(jugador: Player)
	print(`[Servidor] Entró {jugador.Name}`)
end)
