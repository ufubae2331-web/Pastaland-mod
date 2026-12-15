--!strict
-- Crea (servidor) u obtiene (cliente) los RemoteEvents y RemoteFunctions del juego.
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local RunService = game:GetService("RunService")

local EVENTOS = {
	"EstadoLobby", -- servidor → cliente: salas disponibles y la tuya
	"DatosJugador", -- servidor → cliente: monedas, mejoras, recetas...
	"EstadoPartida", -- servidor → cliente: fase, tiempo, tareas...
	"Efecto", -- servidor → cliente: textos flotantes, avisos, confeti
	"Conducir", -- cliente → servidor: volante y acelerador
	"Amasar", -- cliente → servidor: un toque de amasar
	"Ajustes", -- cliente → servidor: guardar volumen, gráficos...
}
local FUNCIONES = {
	"AccionLobby",
	"Comprar",
	"AccionPartida",
	"Reclamar", -- recompensa diaria y regalos por tiempo
}

local carpeta: Folder
if RunService:IsServer() then
	local existente = ReplicatedStorage:FindFirstChild("Remotos")
	if existente then
		carpeta = existente :: Folder
	else
		carpeta = Instance.new("Folder")
		carpeta.Name = "Remotos"
		carpeta.Parent = ReplicatedStorage
	end
	for _, nombre in EVENTOS do
		if not carpeta:FindFirstChild(nombre) then
			local e = Instance.new("RemoteEvent")
			e.Name = nombre
			e.Parent = carpeta
		end
	end
	for _, nombre in FUNCIONES do
		if not carpeta:FindFirstChild(nombre) then
			local f = Instance.new("RemoteFunction")
			f.Name = nombre
			f.Parent = carpeta
		end
	end
else
	carpeta = ReplicatedStorage:WaitForChild("Remotos") :: Folder
end

local Remotos = {}

function Remotos.evento(nombre: string): RemoteEvent
	return carpeta:WaitForChild(nombre) :: RemoteEvent
end

function Remotos.funcion(nombre: string): RemoteFunction
	return carpeta:WaitForChild(nombre) :: RemoteFunction
end

return Remotos
