-- Abre la ventana de Roblox para invitar amigos a jugar.
local Players = game:GetService("Players")
local SocialService = game:GetService("SocialService")

local Invitar = {}

function Invitar.abrir(): (boolean, string?)
	local jugador = Players.LocalPlayer
	local ok, puede = pcall(function()
		return SocialService:CanSendGameInviteAsync(jugador)
	end)
	if not ok or not puede then
		return false, "💌 Ahora no se pueden enviar invitaciones (en Studio no funciona)"
	end
	local abierto = pcall(function()
		SocialService:PromptGameInvite(jugador)
	end)
	return abierto, nil
end

return Invitar
