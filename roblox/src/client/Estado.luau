-- Estado del cliente recibido del servidor, con un aviso cada vez que algo cambia.
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local Remotos = require(ReplicatedStorage:WaitForChild("Shared").Remotos)

local Estado = {
	datos = nil :: any, -- perfil del jugador
	lobby = nil :: any, -- salas
	partida = nil :: any, -- nil = estás en el lobby
}

local cambio = Instance.new("BindableEvent")
Estado.Cambio = cambio.Event -- (clave: "datos" | "lobby" | "partida")

Remotos.evento("DatosJugador").OnClientEvent:Connect(function(datos)
	Estado.datos = datos
	cambio:Fire("datos")
end)
Remotos.evento("EstadoLobby").OnClientEvent:Connect(function(lobby)
	Estado.lobby = lobby
	cambio:Fire("lobby")
end)
Remotos.evento("EstadoPartida").OnClientEvent:Connect(function(partida)
	local antes = Estado.partida
	Estado.partida = partida
	cambio:Fire("partida", antes)
end)

return Estado
