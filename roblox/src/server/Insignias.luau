-- Comprueba logros, da su premio y, si tienen ID, la insignia de Roblox.
local BadgeService = game:GetService("BadgeService")
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Logros = require(Shared.Logros)
local Remotos = require(Shared.Remotos)
local Tema = require(Shared.Tema)
local Formato = require(Shared.Formato)
local Datos = require(script.Parent.Datos)

local eventoEfecto = Remotos.evento("Efecto")

local Insignias = {}

function Insignias.revisar(jugador: Player)
	local perfil = Datos.obtener(jugador)
	if not perfil then
		return
	end
	for _, logro in Logros.lista do
		if not perfil.logros[logro.id] and logro.cumple(perfil) then
			perfil.logros[logro.id] = true
			local premio = logro.premio
			Datos.sumarMonedas(jugador, premio)
			eventoEfecto:FireClient(jugador, {
				tipo = "logro",
				texto = `{logro.emoji} ¡Logro: {logro.nombre}! +🪙 {Formato.numero(premio)}`,
				color = Tema.Colores.Morado,
			})
			if logro.insignia ~= 0 then
				task.spawn(pcall, function()
					BadgeService:AwardBadgeAsync(jugador.UserId, logro.insignia)
				end)
			end
		end
	end
end

function Insignias.iniciar()
	Datos.Cargado:Connect(function(jugador)
		task.delay(3, Insignias.revisar, jugador)
	end)
end

return Insignias
