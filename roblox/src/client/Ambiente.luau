-- Hora del día y música según la fase (solo en este cliente: cada grupo ve su propio cielo).
local Lighting = game:GetService("Lighting")
local TweenService = game:GetService("TweenService")

local Estado = require(script.Parent.Estado)
local Sonidos = require(script.Parent.Sonidos)

local HORAS = {
	lobby = 14,
	viaje = 11.5,
	montaje = 15.5,
	servicio = 17,
	resumen = 18.4, -- atardecer
}

local Ambiente = {}

function Ambiente.iniciar()
	local function aplicar()
		local p = Estado.partida
		local fase = if p then p.fase else "lobby"
		TweenService:Create(Lighting, TweenInfo.new(3, Enum.EasingStyle.Sine), { ClockTime = HORAS[fase] or 14 }):Play()
		Sonidos.musica(if fase == "lobby" then "lobby" elseif fase == "viaje" then "viaje" else "servicio")
	end
	Estado.Cambio:Connect(function(clave, antes)
		if clave == "partida" then
			local fase = Estado.partida and Estado.partida.fase
			local faseAntes = antes and antes.fase
			if fase ~= faseAntes then
				aplicar()
			end
		end
	end)
	aplicar()
end

return Ambiente
