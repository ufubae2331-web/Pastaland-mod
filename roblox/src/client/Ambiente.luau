-- Hora del día y música según la fase (solo en este cliente: cada grupo ve su propio cielo).
local Lighting = game:GetService("Lighting")
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local RunService = game:GetService("RunService")
local TweenService = game:GetService("TweenService")

local Temporadas = require(ReplicatedStorage:WaitForChild("Shared"):WaitForChild("Temporadas"))
local Estado = require(script.Parent.Estado)
local Sonidos = require(script.Parent.Sonidos)
local Ajustes = require(script.Parent.Ajustes)

local HORAS = {
	lobby = 14,
	viaje = 11.5,
	montaje = 15.5,
	servicio = 17,
	resumen = 18.4, -- atardecer
}

local Ambiente = {}

-- Eventos de temporada: tinte de color y nieve que sigue a la cámara.
local function iniciarTemporada()
	local temporada = Temporadas.activa(os.time())
	if not temporada then
		return
	end
	if temporada.tinte then
		local tinte = Instance.new("ColorCorrectionEffect")
		tinte.Name = "TinteTemporada"
		tinte.TintColor = temporada.tinte
		tinte.Saturation = 0.1
		tinte.Parent = Lighting
	end
	if not temporada.nieve then
		return
	end
	local nube = Instance.new("Part")
	nube.Name = "Nieve"
	nube.Anchored = true
	nube.CanCollide = false
	nube.CanQuery = false
	nube.CanTouch = false
	nube.Transparency = 1
	nube.Size = Vector3.new(120, 1, 120)
	local copos = Instance.new("ParticleEmitter")
	copos.Color = ColorSequence.new(Color3.new(1, 1, 1))
	copos.LightEmission = 0.4
	copos.Size = NumberSequence.new(0.35)
	copos.Lifetime = NumberRange.new(6, 8)
	copos.Speed = NumberRange.new(6, 9)
	copos.SpreadAngle = Vector2.new(15, 15)
	copos.EmissionDirection = Enum.NormalId.Bottom
	copos.Acceleration = Vector3.new(1.5, 0, 0)
	copos.Rate = 90
	copos.Parent = nube
	nube.Parent = workspace
	RunService.RenderStepped:Connect(function()
		local camara = workspace.CurrentCamera
		if camara then
			nube.CFrame = CFrame.new(camara.CFrame.Position + Vector3.new(0, 35, 0))
		end
		copos.Enabled = not Ajustes.valores.graficosBajos
	end)
end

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
	iniciarTemporada()
end

return Ambiente
